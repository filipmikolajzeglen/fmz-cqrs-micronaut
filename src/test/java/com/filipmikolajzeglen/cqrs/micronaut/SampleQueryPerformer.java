package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.QueryPerformer;
import com.filipmikolajzeglen.cqrs.core.ResultStrategy;
import jakarta.inject.Singleton;

@Singleton
class SampleQueryPerformer implements QueryPerformer<SampleQuery, String>
{
   @Override
   public <RESULT> RESULT perform(SampleQuery query, ResultStrategy<String, RESULT> resultStrategy)
   {
      return resultStrategy.expandSingle("Result for: " + query.input);
   }
}
