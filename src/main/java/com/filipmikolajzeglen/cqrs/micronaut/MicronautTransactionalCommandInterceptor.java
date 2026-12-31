package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.Command;
import com.filipmikolajzeglen.cqrs.core.CommandInvocation;
import com.filipmikolajzeglen.cqrs.core.ExecutionContextProvider;
import com.filipmikolajzeglen.cqrs.core.TransactionalCommandInterceptor;
import io.micronaut.context.annotation.Requires;
import io.micronaut.transaction.TransactionOperations;
import io.micronaut.transaction.annotation.Transactional;
import io.micronaut.transaction.support.TransactionSynchronization;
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

   public MicronautTransactionalCommandInterceptor(Provider<TransactionOperations<?>> transactions,
         ExecutionContextProvider contexts)
   {
      super(contexts);
      this.transactions = transactions;
   }

   @Override
   @Transactional
   public <TYPE> TYPE intercept(Command<TYPE> command, CommandInvocation<TYPE> next)
   {
      return super.intercept(command, next);
   }

   @Override
   protected void registerAfterCommit(Runnable action)
   {
      var status = transactions.get().findTransactionStatus()
            .orElseThrow(() -> new IllegalStateException("afterCommit requires an active Micronaut transaction"));
      if (status.isCompleted() || status.getTransactionDefinition().isReadOnly().orElse(false))
      {
         throw new IllegalStateException("afterCommit requires an active Micronaut write transaction");
      }
      status.registerSynchronization(new TransactionSynchronization()
      {
         @Override
         public void afterCommit()
         {
            action.run();
         }
      });
   }

   @Override
   protected boolean isRollbackOnly()
   {
      return transactions.get().findTransactionStatus().orElseThrow().isRollbackOnly();
   }
}
