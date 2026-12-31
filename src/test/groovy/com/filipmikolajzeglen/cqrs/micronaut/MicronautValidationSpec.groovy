package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.Dispatcher
import com.filipmikolajzeglen.cqrs.core.ResultStrategy
import com.filipmikolajzeglen.cqrs.core.ValidationInterceptor
import io.micronaut.context.ApplicationContext
import io.micronaut.transaction.TransactionOperations
import jakarta.validation.ConstraintViolationException
import jakarta.validation.Validation
import jakarta.validation.Validator
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator
import spock.lang.Specification

class MicronautValidationSpec extends Specification {
   def "a validator bean enables both command and query validation"() {
      given:
      def factory = Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()
      def ctx = ApplicationContext.builder().singletons(factory.validator).start()
      def dispatcher = ctx.getBean(Dispatcher)
      assert ctx.getBeansOfType(ValidationInterceptor).size() == 1

      when:
      dispatcher.execute(new SampleCommand(' '))

      then:
      def commandError = thrown(ConstraintViolationException)
      commandError.constraintViolations.first().rootBeanClass == SampleCommand

      when:
      dispatcher.perform(new SampleQuery(''), ResultStrategy.single())

      then:
      def queryError = thrown(ConstraintViolationException)
      queryError.constraintViolations.first().rootBeanClass == SampleQuery
      dispatcher.execute(new SampleCommand('valid')) == 'Handled command: valid'
      dispatcher.perform(new SampleQuery('valid'), ResultStrategy.single()) == 'Result for: valid'

      cleanup:
      ctx?.close()
      factory.close()
   }

   def "validation runs once before the FMZ transaction interceptor"() {
      given:
      def validator = Mock(Validator)
      def ctx = ApplicationContext.builder().singletons(validator).properties([
            'datasources.default.url': 'jdbc:h2:mem:' + UUID.randomUUID(),
            'datasources.default.driver-class-name': 'org.h2.Driver'
      ]).start()
      def tx = ctx.getBean(TransactionOperations)
      def dispatcher = ctx.getBean(Dispatcher)

      when:
      dispatcher.execute(new SampleCommand('valid'))
      dispatcher.perform(new SampleQuery('valid'), ResultStrategy.single())

      then:
      2 * validator.validate(_, _) >> {
         assert !tx.findTransactionStatus().present
         [] as Set
      }

      cleanup:
      ctx?.close()
   }

   def "a validator is optional"() {
      given:
      def ctx = ApplicationContext.run()

      expect:
      !ctx.containsBean(ValidationInterceptor)
      ctx.getBean(Dispatcher).execute(new SampleCommand('')) == 'Handled command: '

      cleanup:
      ctx.close()
   }

   def "an application interceptor replaces the default validation bean"() {
      given:
      def validator = Mock(Validator)
      def custom = new ValidationInterceptor(validator)
      def ctx = ApplicationContext.builder().singletons(validator, custom).start()

      expect:
      ctx.getBeansOfType(ValidationInterceptor).toList() == [custom]

      cleanup:
      ctx?.close()
   }
}
