package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.ContextKey
import com.filipmikolajzeglen.cqrs.core.Dispatcher
import com.filipmikolajzeglen.cqrs.core.ExecutionContext
import com.filipmikolajzeglen.cqrs.core.ExecutionContextProvider
import com.filipmikolajzeglen.cqrs.core.event.*
import com.filipmikolajzeglen.cqrs.persistence.event.EventReceiveCommand
import com.filipmikolajzeglen.cqrs.persistence.inbox.InboxContext
import com.filipmikolajzeglen.cqrs.persistence.inbox.InboxResult
import com.filipmikolajzeglen.cqrs.persistence.outbox.*
import io.micronaut.context.ApplicationContext
import jakarta.persistence.EntityManager
import jakarta.persistence.Query
import spock.lang.Specification

class MicronautInboxSpec extends Specification {
   def 'Micronaut discovers typed factory beans and programmatic subscriptions and skips duplicates'() {
      given:
      def mapped = []
      def extra = EventSubscription.of('billing', CreatedEvent, { event ->
         mapped << event
         EnqueueMessageCommand.of('billed.v1', event.label())
      })
      def insert = Stub(Query)
      insert.setParameter(_ as Integer, _) >> insert
      insert.executeUpdate() >> 1
      def inbox = Stub(Query)
      inbox.setParameter(_ as Integer, _) >> inbox
      inbox.executeUpdate() >>> [1, 0, 1]
      def em = Stub(EntityManager) {
         isJoinedToTransaction() >> true
         createNativeQuery(_ as String) >> { String sql -> sql.contains('fmz_inbox') ? inbox : insert }
      }
      def ctx = ApplicationContext.builder().properties(['test.audit.enabled': true]).singletons(em, extra).start()
      def dispatcher = ctx.getBean(Dispatcher)
      def original = new CreatedEvent('ABC')

      when:
      def id = dispatcher.execute(EventPublishCommand.of(original))
      def command = EventReceiveCommand.of('audit', new OutboxMessage(id, 'created.v1', '{"label":"ABC"}'))

      then:
      dispatcher.execute(command) == InboxResult.PROCESSED
      dispatcher.execute(command) == InboxResult.DUPLICATE
      dispatcher.execute(EventReceiveCommand.of('billing', command.message)) == InboxResult.PROCESSED
      ctx.getBean(CreatedEventSubscriptions).mapped == [original]
      mapped == [original]

      cleanup:
      ctx?.close()
   }

   def 'Micronaut resolves typed metadata before claiming and decoding an event, configured=#configured'() {
      given:
      def key = ContextKey.of('source', String)
      def seen = []
      def provider
      def insert = Stub(Query)
      insert.setParameter(_ as Integer, _) >> insert
      insert.executeUpdate() >>> [1, 1, 0]
      def em = Stub(EntityManager) {
         isJoinedToTransaction() >> true
         createNativeQuery(_ as String) >> { String sql ->
            if (sql.contains('fmz_inbox')) seen << provider.current().find(key).orElse('none')
            insert
         }
      }
      def route = EventSubscription.of('billing', CreatedEvent, { event ->
         seen << provider.current().find(key).orElse('none')
         EnqueueMessageCommand.of('billed.v1', event.label())
      })
      def builder = ApplicationContext.builder().singletons(em, route)
      if (configured) builder.singletons(InboxContext.of(key))
      def ctx = builder.start()
      provider = ctx.getBean(ExecutionContextProvider)
      def dispatcher = ctx.getBean(Dispatcher)
      def message = new OutboxMessage(UUID.randomUUID(), 'created.v1', '{"label":"ok"}', [source: 'from-message'])
      def receive = EventReceiveCommand.of('billing', message)

      when:
      provider.runWith(ExecutionContext.empty().with(key, 'outer')) {
         assert dispatcher.execute(receive) == InboxResult.PROCESSED
         assert dispatcher.execute(receive) == InboxResult.DUPLICATE
         assert provider.current().require(key) == 'outer'
      }

      then:
      seen == [configured ? 'from-message' : 'none'] * 3
      provider.current().find(key).empty

      cleanup:
      ctx?.close()

      where:
      configured << [true, false]
   }
}
