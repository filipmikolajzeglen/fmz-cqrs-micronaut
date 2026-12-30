package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.values.Choice
import com.filipmikolajzeglen.values.Input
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
}
