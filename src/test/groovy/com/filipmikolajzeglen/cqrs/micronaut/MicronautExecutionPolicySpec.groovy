package com.filipmikolajzeglen.cqrs.micronaut

import com.filipmikolajzeglen.cqrs.core.*
import io.micronaut.context.ApplicationContext
import org.slf4j.MDC
import spock.lang.Specification

class MicronautExecutionPolicySpec extends Specification {
   static final ContextKey<String> ORIGIN = ContextKey.of('origin', String)
   def calls = []
   def mdc = MdcContext.of().with(ORIGIN, 'source')
   def commandPolicy = ExecutionPolicy.forOperation(RunCommand) { ctx, command ->
      calls << [ctx.require(ORIGIN), MDC.get('source')]
   }
   def queryPolicy = ExecutionPolicy.forOperation(ReadQuery) { ctx, query ->
      calls << [ctx.find(ORIGIN).orElse(null), MDC.get('source')]
      if (ctx.find(ORIGIN).empty) throw new SecurityException('missing origin')
   }

   static class RunCommand extends AutonomousCommand<String> {
      protected String execute(AutonomousCommandContext ctx) {
         ctx.with(ORIGIN, 'inner').perform(new ReadQuery(), ResultStrategy.single()) + '/' + MDC.get('source')
      }
   }

   static class ReadQuery extends AutonomousQuery<String> {
      protected <R> R perform(AutonomousQueryContext ctx, ResultStrategy<String, R> strategy) {
         strategy.expandSingle(MDC.get('source'))
      }
   }

   def 'two independent policy beans see the effective context before each nested operation'() {
      given:
      def ctx = ApplicationContext.builder().singletons(mdc, commandPolicy, queryPolicy).start()

      expect:
      verifyDispatcher(ctx.getBean(Dispatcher))

      cleanup:
      ctx?.close()
   }

   private boolean verifyDispatcher(Dispatcher dispatcher) {
      def scope = ExecutionContext.empty().with(ORIGIN, 'outer')
      assert dispatcher.withContext(scope).execute(new RunCommand()) == 'inner/outer'
      assert MDC.get('source') == null
      try {
         dispatcher.perform(new ReadQuery(), ResultStrategy.single())
         throw new AssertionError('Expected the query policy to reject the operation')
      } catch (SecurityException denied) {
         assert denied.message == 'missing origin'
      }
      assert calls == [['outer', 'outer'], ['inner', 'inner'], [null, null]]
      assert dispatcher.executionContext().find(ORIGIN).empty
      true
   }
}
