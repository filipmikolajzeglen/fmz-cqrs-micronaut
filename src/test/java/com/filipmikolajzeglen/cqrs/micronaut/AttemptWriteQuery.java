package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.AutonomousQuery;
import com.filipmikolajzeglen.cqrs.core.AutonomousQueryContext;
import com.filipmikolajzeglen.cqrs.core.Dispatcher;
import com.filipmikolajzeglen.cqrs.core.ResultStrategy;
import jakarta.inject.Singleton;

/** Test fixture that deliberately bypasses the query context using the injected dispatcher. */
@Singleton
final class AttemptWriteQuery extends AutonomousQuery<String>
{
   private final Dispatcher dispatcher;

   AttemptWriteQuery(Dispatcher dispatcher)
   {
      this.dispatcher = dispatcher;
   }

   @Override
   protected <R> R perform(AutonomousQueryContext context, ResultStrategy<String, R> strategy)
   {
      return strategy.expandSingle(dispatcher.execute(new SampleCommand("forbidden")));
   }
}
