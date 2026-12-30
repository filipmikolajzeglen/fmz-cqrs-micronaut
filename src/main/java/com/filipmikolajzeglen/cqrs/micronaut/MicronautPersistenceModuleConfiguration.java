package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseProjectionQueryPerformer;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseQueryPerformer;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseSuperCommandExecutor;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;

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
    public DatabaseSuperCommandExecutor databaseSuperCommandExecutor(EntityManager entityManager)
    {
        return new DatabaseSuperCommandExecutor(entityManager);
    }
}
