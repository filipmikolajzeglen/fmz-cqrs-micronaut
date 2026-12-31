package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.values.Choice
import com.filipmikolajzeglen.values.Input
import com.filipmikolajzeglen.values.InvalidValueException
import io.micronaut.context.ApplicationContext
import io.micronaut.core.type.Argument
import io.micronaut.json.JsonMapper
import spock.lang.Specification

class MicronautValuesSpec extends Specification {
   def "Micronaut Serde preserves #json including nested values"() {
      given:
      def ctx = ApplicationContext.run()
      def mapper = ctx.getBean(JsonMapper)
      def type = Argument.of(Choice, Argument.of(Input, Boolean))

      expect:
      mapper.readValue(json, type) == value
      mapper.writeValueAsString(type, value) == json

      cleanup:
      ctx.close()

      where:
      json                        | value
      '{}'                        | Choice.useDefault()
      '{"value":null}'            | Choice.of(null)
      '{"value":{}}'              | Choice.of(Input.omitted())
      '{"value":{"value":null}}'  | Choice.of(Input.of(null))
      '{"value":{"value":false}}' | Choice.of(Input.of(false))
   }

   def "the declared element type survives inside collections"() {
      given:
      def ctx = ApplicationContext.run()
      def mapper = ctx.getBean(JsonMapper)
      def type = Argument.of(Input, Argument.listOf(Long))

      when:
      def decoded = mapper.readValue('{"value":[12]}', type)

      then:
      decoded.get().first() instanceof Long
      mapper.writeValueAsString(type, decoded) == '{"value":[12]}'

      cleanup:
      ctx.close()
   }

   def "an invalid envelope cannot silently drop a filter"() {
      given:
      def ctx = ApplicationContext.run()
      def mapper = ctx.getBean(JsonMapper)

      when:
      mapper.readValue(input, Argument.of(Input, Boolean))

      then:
      thrown(IOException)

      cleanup:
      ctx.close()

      where:
      input << ['{"other":false}', '{"value":true,"value":false}', 'true']
   }

   def "a scalar codec also works in a typed nested envelope"() {
      given:
      def ctx = ApplicationContext.run()
      def mapper = ctx.getBean(JsonMapper)
      def type = Argument.of(Choice, Argument.of(Input, Minutes))
      def value = Choice.of(Input.of(new Minutes(15)))

      expect:
      mapper.writeValueAsString(type, value) == '{"value":{"value":15}}'
      mapper.readValue('{"value":{"value":15}}', type) == value
      mapper.readValue('{"value":{"value":null}}', type) == Choice.of(Input.of(null))
      mapper.readValue('{"value":{}}', type) == Choice.of(Input.omitted())

      cleanup:
      ctx.close()
   }

   def "the scalar serde rejects #json and preserves the error code"() {
      given:
      def ctx = ApplicationContext.run()

      when:
      ctx.getBean(JsonMapper).readValue(json, Minutes)

      then:
      def error = thrown(IOException)
      def cause = error
      while (cause.cause != null && !(cause instanceof InvalidValueException)) {
         cause = cause.cause
      }
      cause instanceof InvalidValueException
      cause.code == code

      cleanup:
      ctx.close()

      where:
      json         | code
      '15.9'       | 'value.type'
      '15.0'       | 'value.type'
      '1e2'        | 'value.type'
      '"15"'       | 'value.type'
      'true'       | 'value.type'
      '0'          | 'minutes.positive'
      '-1'         | 'minutes.positive'
      '2147483648' | 'value.overflow'
      '{}'         | 'value.type'
      '[]'         | 'value.type'
   }
}
