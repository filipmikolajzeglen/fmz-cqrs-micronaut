package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.*
import com.filipmikolajzeglen.security.*
import com.filipmikolajzeglen.assemblers.cqrs.*
import java.nio.file.Files
import java.time.Instant
import spock.lang.Specification
import io.micronaut.context.ApplicationContext

class MicronautClientSecuritySpec extends Specification {
   static class ReadQueryDTO extends Query<String> {}

   @ApiOperation(value='sample.read', grpc=['/example.Entities/Read'], rest=['GET /items'])
   static class ReadQueryPerformer implements QueryPerformer<ReadQueryDTO, String> {
      <R> R perform(ReadQueryDTO query, ResultStrategy<String, R> strategy) {
         strategy.expandSingle('found')
      }
   }

   def "a settings bean enables route authorization on the managed dispatcher"() {
      given:
      def file = Files.createTempFile('fmz-clients', '.yml')
      Files.writeString(file, """clients:
  partner:
    token-ref: secret:partner
    grpc: [/example.Entities/Read]
""")
      def token = SecretSource.generateToken()
      def settings = new ClientSettings(file, { new SecretSource.Secret(token, Instant.MAX) } as SecretSource,
            AccessRules.forUser({ AccessGrants.none() }).build())

      def ctx = ApplicationContext.builder().singletons(settings, new ReadQueryPerformer()).start()

      expect:
      verifyAccess(ctx, token)

      cleanup:
      ctx?.close()
      Files.deleteIfExists(file)
   }

   private boolean verifyAccess(def context, String token) {
      def api = context.getBean(ClientApi)
      def dto = new ReadQueryDTO()
      def bearer = 'Bearer ' + token
      assert api.perform('partner', bearer, ApiRoute.grpc('/example.Entities/Read'), dto, ResultStrategy.single()) == 'found'
      try {
         context.getBean(Dispatcher).perform(dto, ResultStrategy.single())
         assert false
      } catch (ClientDirectory.Unauthorized expected) {}
      try {
         api.perform('partner', bearer, ApiRoute.rest('GET /items'), dto, ResultStrategy.single())
         assert false
      } catch (ClientDirectory.Forbidden expected) {}
      assert context.getBean(ClientSecurity).currentClientId().empty
      true
   }
}
