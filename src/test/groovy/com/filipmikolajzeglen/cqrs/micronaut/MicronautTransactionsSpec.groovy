package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.*
import io.micronaut.context.ApplicationContext
import io.micronaut.transaction.TransactionOperations
import io.micronaut.transaction.support.TransactionSynchronization
import spock.lang.Specification

import java.sql.Connection
import java.sql.DriverManager

class MicronautTransactionsSpec extends Specification {
   def url = 'jdbc:h2:mem:' + UUID.randomUUID()
   def ctx = ApplicationContext.run([
         'datasources.default.url': url,
         'datasources.default.username': 'sa',
         'datasources.default.driver-class-name': 'org.h2.Driver'
   ])
   def tx = ctx.getBean(TransactionOperations)
   def dispatcher = ctx.getBean(Dispatcher)

   def setup() {
      tx.executeWrite { status ->
         status.connection.createStatement().withCloseable { it.execute('create table entry_log (id int)') }
      }
   }

   private int entryCount() {
      tx.executeRead { status ->
         status.connection.createStatement().withCloseable { statement ->
            statement.executeQuery('select count(*) from entry_log').withCloseable { rows ->
               rows.next()
               rows.getInt(1)
            }
         }
      }
   }

   def cleanup() {
      ctx.close()
   }

   def 'use managed transaction interceptors and roll back failed writes'() {
      expect:
      !tx.findTransactionStatus().present
      dispatcher.perform(new ReadModeQuery(tx: tx), ResultStrategy.single())
      dispatcher.execute(new StoreCommand(tx: tx)) == 1

      when:
      dispatcher.execute(new StoreCommand(tx: tx, fail: true))

      then:
      def error = thrown(IllegalStateException)
      error.message == 'abort'
      !tx.findTransactionStatus().present
      entryCount() == 1
   }

   static class StoreCommand extends AutonomousCommand<Integer> {
      TransactionOperations tx
      boolean fail
      boolean checked

      protected Integer execute(AutonomousCommandContext context) {
         def status = tx.findTransactionStatus().orElseThrow()
         assert !status.transactionDefinition.isReadOnly().orElse(false)
         def n = status.connection.createStatement().withCloseable { it.executeUpdate('insert into entry_log values (1)') }
         assert context.perform(new SameConnectionQuery(tx: tx, expected: status.connection), ResultStrategy.single())
         if (checked) throw new IOException('checked failure')
         if (fail) throw new IllegalStateException('abort')
         return n
      }
   }

   static class ReadModeQuery extends AutonomousQuery<Boolean> {
      TransactionOperations tx

      protected <R> R perform(AutonomousQueryContext context, ResultStrategy<Boolean, R> strategy) {
         def status = tx.findTransactionStatus().orElseThrow()
         return strategy.expandSingle(status.transactionDefinition.isReadOnly().orElse(false))
      }
   }

   static class SameConnectionQuery extends AutonomousQuery<Boolean> {
      TransactionOperations tx
      java.sql.Connection expected

      protected <R> R perform(AutonomousQueryContext context, ResultStrategy<Boolean, R> strategy) {
         return strategy.expandSingle(tx.findTransactionStatus().orElseThrow().connection.is(expected))
      }
   }

   def 'an outer failure rolls back a successful nested command'() {
      when:
      dispatcher.execute(new OuterCommand(tx: tx))

      then:
      def error = thrown(IllegalStateException)
      error.message == 'outer failure'
      !tx.findTransactionStatus().present
      entryCount() == 0
   }

   static class OuterCommand extends AutonomousCommand<Void> {
      TransactionOperations tx

      protected Void execute(AutonomousCommandContext context) {
         assert context.execute(new StoreCommand(tx: tx)) == 1
         throw new IllegalStateException('outer failure')
      }
   }

   def "a query cannot dispatch commands directly or inside a write transaction"() {
      given:
      def query = ctx.getBean(AttemptWriteQuery)

      when:
      dispatcher.perform(query, ResultStrategy.single())

      then:
      thrown(CommandInQueryException)
      !tx.findTransactionStatus().present

      when:
      dispatcher.execute(new InsertThenQueryCommand(tx: tx, query: query))

      then:
      thrown(CommandInQueryException)
      !tx.findTransactionStatus().present
      entryCount() == 0
      dispatcher.execute(new SampleCommand('allowed')) == 'Handled command: allowed'
   }

   static class InsertThenQueryCommand extends AutonomousCommand<String> {
      TransactionOperations tx
      AttemptWriteQuery query

      protected String execute(AutonomousCommandContext context) {
         context.execute(new StoreCommand(tx: tx))
         return context.perform(query, ResultStrategy.single())
      }
   }

   def 'catching the failure of a nested command cannot commit any of the writes'() {
      given:
      def outer = new CatchFailureCommand(tx: tx)

      when:
      dispatcher.execute(outer)

      then:
      def error = thrown(CommandRollbackException)
      error.cause.is(outer.caught)
      error.message.contains('CatchFailureCommand')
      outer.caught?.message == 'abort'
      outer.rollbackOnly
      !outer.notified
      outer.reachedEnd
      !tx.findTransactionStatus().present
      entryCount() == 0

      when:
      dispatcher.execute(new StoreCommand(tx: tx))

      then:
      entryCount() == 1
   }

   static class CatchFailureCommand extends AutonomousCommand<String> {
      TransactionOperations tx
      Exception caught
      boolean checked
      boolean rollbackOnly
      boolean notified
      boolean reachedEnd

      protected String execute(AutonomousCommandContext context) {
         context.afterCommit { notified = true }
         insert(10)
         try {
            context.execute(new StoreCommand(tx: tx, fail: true, checked: checked))
         } catch (Exception failure) {
            caught = failure
            rollbackOnly = tx.findTransactionStatus().orElseThrow().isRollbackOnly()
         }
         insert(20)
         reachedEnd = true
         return 'ignored'
      }

      private void insert(int id) {
         tx.findTransactionStatus().orElseThrow().connection.prepareStatement('insert into entry_log values (?)').withCloseable {
            it.setInt(1, id)
            it.executeUpdate()
         }
      }
   }

   def 'a checked failure escaping a nested command also marks the shared transaction'() {
      given:
      def outer = new CatchFailureCommand(tx: tx, checked: true)

      when:
      dispatcher.execute(outer)

      then:
      def error = thrown(CommandRollbackException)
      error.cause instanceof IOException
      error.cause.message == 'checked failure'
      outer.rollbackOnly && outer.reachedEnd
      entryCount() == 0
   }

   def 'catching a nested rollback at a third level preserves the same original failure'() {
      given:
      def middle = new CatchFailureCommand(tx: tx)
      def outer = new CatchRollbackCommand(inner: middle)

      when:
      dispatcher.execute(outer)

      then:
      def error = thrown(CommandRollbackException)
      error.is(outer.caught)
      error.cause.is(middle.caught)
      entryCount() == 0
   }

   static class CatchRollbackCommand extends AutonomousCommand<String> {
      CatchFailureCommand inner
      CommandRollbackException caught

      protected String execute(AutonomousCommandContext context) {
         try {
            return context.execute(inner)
         } catch (CommandRollbackException failure) {
            caught = failure
            return 'ignored'
         }
      }
   }

   def 'a version conflict during commit preserves the failure and rolls back earlier writes'() {
      given:
      tx.executeWrite { status ->
         status.connection.createStatement().withCloseable { statement ->
            statement.execute('create table item (id int primary key, revision int)')
            statement.executeUpdate('insert into item values (1, 0)')
         }
      }
      def command = new StaleUpdateCommand(tx: tx, url: url)

      when:
      dispatcher.execute(command)

      then:
      def error = thrown(ConcurrentModificationException)
      error.message == 'stale revision'
      command.reachedEnd
      !command.notified
      !tx.findTransactionStatus().present
      entryCount() == 0
      tx.executeRead { status -> revision(status.connection) } == 1
   }

   private static int revision(Connection connection) {
      connection.createStatement().withCloseable { statement ->
         statement.executeQuery('select revision from item where id = 1').withCloseable { rows ->
            assert rows.next()
            rows.getInt(1)
         }
      }
   }

   static class StaleUpdateCommand extends AutonomousCommand<Void> {
      TransactionOperations tx
      String url
      boolean reachedEnd
      boolean notified

      protected Void execute(AutonomousCommandContext context) {
         def status = tx.findTransactionStatus().orElseThrow()
         def expected = MicronautTransactionsSpec.revision(status.connection)
         context.execute(new StoreCommand(tx: tx))
         // Bypass the transaction-bound datasource proxy for the competing writer.
         DriverManager.getConnection(url, 'sa', '').withCloseable { connection ->
            connection.createStatement().withCloseable { statement ->
               assert statement.executeUpdate('update item set revision = revision + 1 where id = 1') == 1
            }
         }
         status.registerSynchronization(new VersionedUpdate(connection: status.connection, expected: expected))
         context.afterCommit { notified = true }
         reachedEnd = true
         return null
      }
   }

   // JDBC has no automatic version check. Delay the conditional update until commit.
   static class VersionedUpdate implements TransactionSynchronization {
      Connection connection
      int expected

      @Override
      void beforeCommit(boolean readOnly) {
         def sql = 'update item set revision = revision + 1 where id = 1 and revision = ?'
         connection.prepareStatement(sql).withCloseable { statement ->
            statement.setInt(1, expected)
            if (statement.executeUpdate() == 0) throw new ConcurrentModificationException('stale revision')
         }
      }
   }

   static class WorkCommand extends AutonomousCommand<Void> {
      Closure work

      protected Void execute(AutonomousCommandContext context) {
         work(context)
         return null
      }
   }

   private int committedRows() {
      DriverManager.getConnection(url, 'sa', '').withCloseable { connection ->
         connection.createStatement().withCloseable { statement ->
            statement.executeQuery('select count(*) from entry_log').withCloseable { rows ->
               assert rows.next()
               rows.getInt(1)
            }
         }
      }
   }

   def 'nested registrations wait for the physical commit and can observe the row from a new connection'() {
      given:
      def events = []
      def afterCommit = ctx.getBean(AfterCommit)
      def inner = new WorkCommand(work: { nested ->
         nested.execute(new StoreCommand(tx: tx))
         afterCommit.register { events << committedRows() }
      })
      def outer = new WorkCommand(work: { command ->
         command.afterCommit { events << 'first' }
         command.execute(inner)
         dispatcher.afterCommit { events << 'last' }
         assert events.empty
         assert committedRows() == 0
      })

      when:
      dispatcher.execute(outer)

      then:
      events == ['first', 1, 'last']

      when:
      dispatcher.afterCommit { events << 'outside' }

      then:
      thrown(IllegalStateException)
      events == ['first', 1, 'last']
   }

   def 'the application transaction owns the callback when rollback is #rollback'() {
      given:
      def events = []

      when:
      tx.executeWrite { status ->
         dispatcher.execute(new WorkCommand(work: { command ->
            command.execute(new StoreCommand(tx: tx))
            command.afterCommit { events << committedRows() }
         }))
         assert events.empty
         if (rollback) status.setRollbackOnly()
         return null
      }

      then:
      events == (rollback ? [] : [1])
      committedRows() == (rollback ? 0 : 1)

      where:
      rollback << [true, false]
   }

   def 'outer failure discards nested registrations and the next command runs only its own action'() {
      given:
      def events = []
      def inner = new WorkCommand(work: { command -> command.afterCommit { events << 'aborted' } })

      when:
      dispatcher.execute(new WorkCommand(work: { command ->
         command.execute(inner)
         throw new IllegalStateException('outer failure')
      }))

      then:
      thrown(IllegalStateException)
      events.empty

      when:
      dispatcher.execute(new WorkCommand(work: { command -> command.afterCommit { events << 'committed' } }))

      then:
      events == ['committed']
   }

   def 'a failed notification reports that the write already committed'() {
      given:
      def cause = new IllegalArgumentException('notification failed')
      def events = []

      when:
      dispatcher.execute(new WorkCommand(work: { command ->
         command.execute(new StoreCommand(tx: tx))
         command.afterCommit {
            events << 'first'
            throw cause
         }
         command.afterCommit { events << 'second' }
      }))

      then:
      def error = thrown(AfterCommitException)
      error.cause.is(cause)
      events == ['first']
      committedRows() == 1
   }

   def 'registration in a command that joins a read-only transaction is rejected'() {
      given:
      def events = []

      when:
      tx.executeRead { status ->
         dispatcher.execute(new WorkCommand(work: { command -> command.afterCommit { events << 'unexpected' } }))
         return null
      }

      then:
      def error = thrown(IllegalStateException)
      error.message.contains('write transaction')
      events.empty
   }

   static class ReadContextQuery extends AutonomousQuery<String> {
      ContextKey<String> key

      protected <R> R perform(AutonomousQueryContext context, ResultStrategy<String, R> strategy) {
         return strategy.expandSingle(context.require(key))
      }
   }

   def 'the provider, nested dispatch and afterCommit share a scope up to the owning transaction, rollback=#rollback'() {
      given:
      def provider = ctx.getBean(ExecutionContextProvider)
      def callbacks = ctx.getBean(AfterCommit)
      def key = ContextKey.forAfterCommit('correlation', String)
      def local = ContextKey.of('session', String)
      def scope = ExecutionContext.empty().with(key, 'outer').with(local, 'private')
      def events = []
      def inner = new WorkCommand(work: { nested ->
         assert provider.current().require(key) == 'inner'
         assert nested.require(local) == 'private'
         assert dispatcher.perform(new ReadContextQuery(key: key), ResultStrategy.single()) == 'inner'
         callbacks.register {
            assert provider.current().find(local).empty
            events << provider.current().require(key)
         }
      })
      def outer = new WorkCommand(work: { command ->
         command.with(key, 'inner').execute(inner)
         assert provider.current().require(key) == 'outer'
         command.afterCommit {
            assert provider.current().find(local).empty
            events << provider.current().require(key)
         }
      })

      when:
      provider.runWith(ExecutionContext.empty().with(key, 'caller').with(local, 'unrelated')) {
         tx.executeWrite { status ->
            dispatcher.withContext(scope).execute(outer)
            assert provider.current().require(key) == 'caller'
            assert events.empty
            if (rollback) status.setRollbackOnly()
            return null
         }
         assert provider.current().require(key) == 'caller'
         assert provider.current().require(local) == 'unrelated'
      }

      then:
      events == (rollback ? [] : ['inner', 'outer'])
      provider.current().find(key).empty
      provider.current().find(local).empty

      where:
      rollback << [true, false]
   }

   def 'a failed afterCommit callback cannot leave metadata on the next request'() {
      given:
      def provider = ctx.getBean(ExecutionContextProvider)
      def key = ContextKey.forAfterCommit('request', String)
      def failure = new IllegalStateException('failed callback')

      when:
      dispatcher.withContext(ExecutionContext.empty().with(key, 'root')).execute(new WorkCommand(work: { command ->
         command.with(key, 'callback').afterCommit {
            assert provider.current().require(key) == 'callback'
            throw failure
         }
      }))

      then:
      def error = thrown(AfterCommitException)
      error.cause.is(failure)
      provider.current().find(key).empty
      dispatcher.execute(new WorkCommand(work: { command -> assert command.find(key).empty })) == null
   }
}
