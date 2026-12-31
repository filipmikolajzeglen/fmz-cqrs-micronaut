package com.filipmikolajzeglen.cqrs.micronaut;

import java.util.ArrayList;
import java.util.Optional;

import com.filipmikolajzeglen.cqrs.core.event.EventSubscription;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseProjectionQueryPerformer;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseQueryPerformer;
import com.filipmikolajzeglen.cqrs.persistence.database.DatabaseSuperCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.event.EventCodec;
import com.filipmikolajzeglen.cqrs.persistence.event.EventPublishCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.event.EventReceiveCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.inbox.InboxContext;
import com.filipmikolajzeglen.cqrs.persistence.inbox.ProcessInboxMessageCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.outbox.EnqueueMessageCommandExecutor;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxContext;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxSender;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxSettings;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxWorker;
import io.micronaut.context.BeanContext;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.env.Environment;
import io.micronaut.json.JsonMapper;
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
    public ProcessInboxMessageCommandExecutor processInboxMessageCommandExecutor(EntityManager entityManager,
          Optional<InboxContext> inbox)
    {
        return new ProcessInboxMessageCommandExecutor(entityManager, inbox.orElseGet(InboxContext::of));
    }

    @Singleton
    @Requires(missingBeans = EventCodec.class)
    EventCodec eventCodec(JsonMapper mapper)
    {
        return new MicronautEventCodec(mapper);
    }

    @Singleton
    EventPublishCommandExecutor eventPublishCommandExecutor(EventCodec codec)
    {
        return new EventPublishCommandExecutor(codec);
    }

    @Singleton
    EventReceiveCommandExecutor eventReceiveCommandExecutor(EventCodec codec, BeanContext beans,
          Optional<InboxContext> inbox)
    {
        // Programmatic singletons lack the generic metadata Micronaut uses for list injection.
        var subscriptions = new ArrayList<EventSubscription<?>>();
        beans.getBeansOfType(EventSubscription.class).forEach(subscriptions::add);
        return new EventReceiveCommandExecutor(codec, subscriptions, inbox.orElseGet(InboxContext::of));
    }

    @Singleton
    public EnqueueMessageCommandExecutor enqueueMessageCommandExecutor(EntityManager entityManager,
          Optional<OutboxContext> outboxContext)
    {
        return new EnqueueMessageCommandExecutor(entityManager, outboxContext.orElseGet(OutboxContext::of));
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
