package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.persistence.database.JpaTransactionCheck;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.annotation.Nullable;
import jakarta.persistence.EntityManager;

/** Run even when the dispatcher and database executors are lazy. */
@Context
@Requires(classes = EntityManager.class, beans = EntityManager.class)
@Requires(property = JpaTransactionCheck.PROPERTY, value = "true")
final class MicronautJpaTransactionCheck
{
   MicronautJpaTransactionCheck(EntityManager entityManager, @Nullable MicronautTransactionalCommandInterceptor transactions)
   {
      JpaTransactionCheck.verify(entityManager, transactions);
   }
}
