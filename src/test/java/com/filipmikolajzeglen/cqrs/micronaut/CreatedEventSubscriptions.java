package com.filipmikolajzeglen.cqrs.micronaut;

import java.util.ArrayList;
import java.util.List;

import com.filipmikolajzeglen.cqrs.core.event.EventSubscription;
import com.filipmikolajzeglen.cqrs.persistence.outbox.EnqueueMessageCommand;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;

@Factory
@Requires(property = "test.audit.enabled", value = "true")
public class CreatedEventSubscriptions
{
   public final List<CreatedEvent> mapped = new ArrayList<>();

   @Singleton
   EventSubscription<CreatedEvent> auditSubscription()
   {
      return EventSubscription.of("audit", CreatedEvent.class, event -> {
         mapped.add(event);
         return EnqueueMessageCommand.of("logged.v1", event.label());
      });
   }
}
