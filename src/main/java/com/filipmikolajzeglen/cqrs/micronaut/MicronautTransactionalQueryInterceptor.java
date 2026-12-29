package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.Query;
import com.filipmikolajzeglen.cqrs.core.QueryInvocation;
import com.filipmikolajzeglen.cqrs.core.ResultStrategy;
import com.filipmikolajzeglen.cqrs.core.TransactionalQueryInterceptor;
import io.micronaut.context.annotation.Requires;
import io.micronaut.transaction.TransactionOperations;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;

/**
 * Transactional query interceptor for Micronaut.
 * Marks query handling as read-only transactional using Micronaut's @Transactional(readOnly = true) support.
 */
@Singleton
@Requires(beans = TransactionOperations.class)
public class MicronautTransactionalQueryInterceptor extends TransactionalQueryInterceptor
{
   @Override
   @Transactional(readOnly = true)
   public <TYPE, RESULT> RESULT intercept(Query<TYPE> query, ResultStrategy<TYPE, RESULT> resultStrategy,
         QueryInvocation<TYPE, RESULT> next)
   {
      return super.intercept(query, resultStrategy, next);
   }
}
