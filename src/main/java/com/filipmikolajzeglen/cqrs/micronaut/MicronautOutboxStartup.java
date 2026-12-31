package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxSettings;
import com.filipmikolajzeglen.cqrs.persistence.outbox.OutboxWorker;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.event.ApplicationEventListener;
import io.micronaut.context.event.StartupEvent;

@Context
@Requires(property = OutboxSettings.ENABLED, value = "true")
final class MicronautOutboxStartup implements ApplicationEventListener<StartupEvent>
{
   private final OutboxWorker worker;

   MicronautOutboxStartup(OutboxWorker worker)
   {
      this.worker = worker;
   }

   @Override
   public void onApplicationEvent(StartupEvent event)
   {
      worker.start();
   }
}
