package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.Dispatcher
import com.filipmikolajzeglen.cqrs.core.ResultStrategy
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseProjectionQueryHandler
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseCommandHandler
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseSuperCommandHandler
import io.micronaut.context.ApplicationContext
import jakarta.persistence.EntityManager
import spock.lang.Specification

class MicronautDispatcherConfigurationSpec extends Specification {
   def 'create dispatcher and execute handlers without a persistence unit'() {
      given:
      def ctx = ApplicationContext.run()
      def dispatcher = ctx.getBean(Dispatcher)

      expect:
      ctx.getBean(SampleCommandHandler)
      ctx.getBean(SampleQueryHandler)
      !ctx.containsBean(DatabaseCommandHandler)
      dispatcher.execute(new SampleCommand('test')) == 'Handled command: test'
      dispatcher.perform(new SampleQuery('test'), ResultStrategy.single()) == 'Result for: test'

      cleanup:
      ctx.close()
   }

   def 'include persistence handlers with an EntityManager'() {
      given:
      def ctx = ApplicationContext.builder().singletons(Stub(EntityManager)).start()

      expect:
      ctx.getBean(DatabaseCommandHandler)
      ctx.getBean(DatabaseProjectionQueryHandler)
      ctx.getBean(DatabaseSuperCommandHandler)
      ctx.getBean(Dispatcher)

      cleanup:
      ctx.close()
   }
}
