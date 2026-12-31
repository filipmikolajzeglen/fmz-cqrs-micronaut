package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.*
import io.micronaut.context.ApplicationContext
import io.micronaut.transaction.TransactionOperations
import spock.lang.Specification

class MicronautTransactionsSpec extends Specification {
   def ctx = ApplicationContext.run([
         'datasources.default.url': 'jdbc:h2:mem:' + UUID.randomUUID(),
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

      protected Integer execute(AutonomousCommandContext context) {
         def status = tx.findTransactionStatus().orElseThrow()
         assert !status.transactionDefinition.isReadOnly().orElse(false)
         def n = status.connection.createStatement().withCloseable { it.executeUpdate('insert into entry_log values (1)') }
         assert context.perform(new SameConnectionQuery(tx: tx, expected: status.connection), ResultStrategy.single())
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
}
