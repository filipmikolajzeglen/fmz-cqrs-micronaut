package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.Command;
import com.filipmikolajzeglen.cqrs.core.CommandInvocation;
import com.filipmikolajzeglen.cqrs.core.TransactionalCommandInterceptor;
import io.micronaut.context.annotation.Requires;
import io.micronaut.transaction.TransactionOperations;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Transactional command interceptor for Micronaut.
 * Marks command handling as transactional using Micronaut's @Transactional support.
 */
@Singleton
@Requires(beans = TransactionOperations.class)
public class MicronautTransactionalCommandInterceptor extends TransactionalCommandInterceptor
{
   private final Provider<TransactionOperations<?>> transactions;

   public MicronautTransactionalCommandInterceptor(Provider<TransactionOperations<?>> transactions)
   {
      this.transactions = transactions;
   }

   @Override
   @Transactional
   public <TYPE> TYPE intercept(Command<TYPE> command, CommandInvocation<TYPE> next)
   {
      return super.intercept(command, next);
   }

   @Override
   protected boolean isRollbackOnly()
   {
      return transactions.get().findTransactionStatus().orElseThrow().isRollbackOnly();
   }
}
