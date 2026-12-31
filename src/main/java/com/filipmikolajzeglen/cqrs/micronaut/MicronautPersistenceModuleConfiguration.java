package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseProjectionQueryPerformer;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseQueryPerformer;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseSuperCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.outbox.EnqueueMessageCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxSender;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxSettings;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxWorker;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.env.Environment;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

/**
 * Micronaut factory for registering CQRS persistence components as singleton beans.
 * <p>
 * Registers {@link DatabaseCommandExecutor} and {@link DatabaseQueryPerformer} using the application's {@link EntityManager}.
 * These beans allow the CQRS dispatcher to dispatch persistence commands and queries.
 */
@Factory
@Requires(classes = EntityManager.class, beans = EntityManager.class)
public class MicronautPersistenceModuleConfiguration
{
    /**
     * Registers a {@link DatabaseQueryPerformer} singleton for handling database queries.
     *
     * @param entityManager the JPA entity manager
     * @return a new {@link DatabaseQueryPerformer} instance
     */
    @Singleton
    public DatabaseQueryPerformer<?> databaseQueryPerformer(EntityManager entityManager)
    {
        return new DatabaseQueryPerformer<>(entityManager);
    }

    /**
     * Registers a {@link DatabaseCommandExecutor} singleton for handling database commands.
     *
     * @param entityManager the JPA entity manager
     * @return a new {@link DatabaseCommandExecutor} instance
     */
    @Singleton
    public DatabaseCommandExecutor<?> databaseCommandExecutor(EntityManager entityManager)
    {
        return new DatabaseCommandExecutor<>(entityManager);
    }

    @Singleton
    public DatabaseProjectionQueryPerformer<?, ?> databaseProjectionQueryPerformer(EntityManager entityManager)
    {
        return new DatabaseProjectionQueryPerformer<>(entityManager);
    }

    @Singleton
    public EnqueueMessageCommandExecutor enqueueMessageCommandExecutor(EntityManager entityManager)
    {
        return new EnqueueMessageCommandExecutor(entityManager);
    }

    @Bean(preDestroy = "close")
    @Singleton
    @Requires(property = OutboxSettings.ENABLED, value = "true")
    OutboxWorker outboxWorker(EntityManagerFactory factory, OutboxSender sender, Environment environment)
    {
        return new OutboxWorker(factory, sender,
              OutboxSettings.from(key -> environment.getProperty(key, String.class).orElse(null)));
    }

    @Singleton
    public DatabaseSuperCommandExecutor databaseSuperCommandExecutor(EntityManager entityManager)
    {
        return new DatabaseSuperCommandExecutor(entityManager);
    }
}
