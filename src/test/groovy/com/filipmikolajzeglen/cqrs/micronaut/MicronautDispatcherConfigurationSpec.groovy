package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.Dispatcher
import com.filipmikolajzeglen.cqrs.core.ResultStrategy
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseProjectionQueryPerformer
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseCommandExecutor
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseSuperCommandExecutor
import io.micronaut.context.ApplicationContext
import jakarta.persistence.EntityManager
import spock.lang.Specification

class MicronautDispatcherConfigurationSpec extends Specification {
   def 'create dispatcher and invoke operations without a persistence unit'() {
      given:
      def ctx = ApplicationContext.run()
      def dispatcher = ctx.getBean(Dispatcher)

      expect:
      ctx.getBean(SampleCommandExecutor)
      ctx.getBean(SampleQueryPerformer)
      !ctx.containsBean(DatabaseCommandExecutor)
      dispatcher.execute(new SampleCommand('test')) == 'Handled command: test'
      dispatcher.perform(new SampleQuery('test'), ResultStrategy.single()) == 'Result for: test'

      cleanup:
      ctx.close()
   }

   def 'include persistence components with an EntityManager'() {
      given:
      def ctx = ApplicationContext.builder().singletons(Stub(EntityManager)).start()

      expect:
      ctx.getBean(DatabaseCommandExecutor)
      ctx.getBean(DatabaseProjectionQueryPerformer)
      ctx.getBean(DatabaseSuperCommandExecutor)
      ctx.getBean(Dispatcher)

      cleanup:
      ctx.close()
   }
}
