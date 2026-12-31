package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.ContextKey
import com.filipmikolajzeglen.cqrs.core.Dispatcher
import com.filipmikolajzeglen.cqrs.core.ExecutionContext
import com.filipmikolajzeglen.cqrs.core.event.EventPublishCommand
import com.filipmikolajzeglen.cqrs.persistence.outbox.*
import io.micronaut.context.ApplicationContext
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityManagerFactory
import jakarta.persistence.EntityTransaction
import jakarta.persistence.Query
import spock.lang.Specification

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class MicronautOutboxSpec extends Specification {
   def 'creating messages does not require the sending service on a producer instance'() {
      given:
      def ctx = ApplicationContext.builder().singletons(Stub(EntityManager)).start()

      expect:
      ctx.getBean(EnqueueMessageCommandExecutor)
      !ctx.containsBean(OutboxWorker)

      cleanup:
      ctx?.close()
   }

   def 'the context starts the outbox poller and stops it when closing'() {
      given:
      def polled = new CountDownLatch(1)
      def tx = Stub(EntityTransaction)
      def check = Stub(Query) { getResultList() >> [] }
      def pending = Stub(Query) {
         getResultList() >> {
            polled.countDown()
            []
         }
      }
      def em = Stub(EntityManager) {
         getTransaction() >> tx
         createNativeQuery(_ as String) >> { String sql -> sql.contains('skip locked') ? pending : check }
      }
      def factory = Stub(EntityManagerFactory) { createEntityManager() >> em }
      def ctx = ApplicationContext.builder()
            .properties(['fmz.cqrs.outbox.enabled': true, 'fmz.cqrs.outbox.poll-interval-ms': 50])
            .singletons(em, factory, Stub(OutboxSender)).start()
      def worker = ctx.getBean(OutboxWorker)

      expect:
      polled.await(5, TimeUnit.SECONDS)

      when:
      ctx.close()

      then:
      worker.dispatchPending() == 0

      when:
      worker.start()

      then:
      thrown(IllegalStateException)

      cleanup:
      ctx?.close()
   }

   def 'enabling delivery without a persistence unit fails at startup'() {
      when:
      def ctx = ApplicationContext.run(['fmz.cqrs.outbox.enabled': true])

      then:
      def error = thrown(RuntimeException)
      error.message.contains('OutboxWorker')

      cleanup:
      ctx?.close()
   }

   def 'the Micronaut producer uses the same export policy for typed events and raw messages, configured=#configured'() {
      given:
      def key = ContextKey.of('requestId', UUID)
      def id = UUID.randomUUID()
      def scope = ExecutionContext.empty().with(key, id).with(ContextKey.forAfterCommit('private', String), 'local')
      def stored = []
      def insert = Stub(Query)
      insert.setParameter(_ as Integer, _) >> { int index, Object value ->
         if (index == 4) stored << value
         insert
      }
      insert.executeUpdate() >> 1
      def em = Stub(EntityManager) {
         isJoinedToTransaction() >> true
         createNativeQuery(_ as String) >> insert
      }
      def builder = ApplicationContext.builder().singletons(em)
      if (configured) builder.singletons(OutboxContext.of(key))
      def ctx = builder.start()
      def dispatcher = ctx.getBean(Dispatcher).withContext(scope)

      when:
      dispatcher.execute(EnqueueMessageCommand.of('topic.v1', 'payload'))
      dispatcher.execute(EventPublishCommand.of(new CreatedEvent('ABC')))

      then:
      stored == [configured ? '{"requestId":"' + id + '"}' : null] * 2

      cleanup:
      ctx?.close()

      where:
      configured << [true, false]
   }
}
