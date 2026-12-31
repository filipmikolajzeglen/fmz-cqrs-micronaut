package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.Dispatcher
import io.micronaut.context.ApplicationContext
import io.micronaut.transaction.TransactionOperations
import jakarta.persistence.EntityManager
import spock.lang.Specification

class MicronautJpaTransactionCheckSpec extends Specification {
   private static Map settings(String... sources) {
      def config = ['fmz.cqrs.jpa.require-transactions': true]
      sources.each { source ->
         config['datasources.' + source + '.url'] = 'jdbc:h2:mem:' + UUID.randomUUID()
         config['datasources.' + source + '.driver-class-name'] = 'org.h2.Driver'
      }
      config
   }

   def 'a standalone dispatcher still starts without persistence'() {
      given:
      def ctx = ApplicationContext.run(settings())

      expect:
      ctx.getBean(Dispatcher)

      cleanup:
      ctx?.close()
   }

   def 'the eager startup check uses the managed command transaction and closes it'() {
      given:
      def em = Mock(EntityManager)
      def ctx = ApplicationContext.builder().properties(settings('default')).singletons(em).build()

      when:
      ctx.start()

      then:
      1 * em.isJoinedToTransaction() >> {
         def status = ctx.getBean(TransactionOperations).findTransactionStatus().orElseThrow()
         !status.transactionDefinition.isReadOnly().orElse(false)
      }
      !ctx.getBean(TransactionOperations).findTransactionStatus().present

      cleanup:
      ctx?.close()
   }

   def "strict JPA startup rejects #scenario before dispatch"() {
      given:
      def ctx = ApplicationContext.builder().properties(settings(*sources)).singletons(Stub(EntityManager)).build()

      when:
      ctx.start()

      then:
      def error = thrown(RuntimeException)
      error.message.contains(message)

      cleanup:
      ctx?.close()

      where:
      scenario                    | sources             | message
      'a missing manager'         | []                  | 'requires a transaction manager'
      'an unrelated JDBC manager' | ['default']         | 'did not join'
      'two unqualified managers'  | ['first', 'second'] | 'unambiguous default'
   }
}
