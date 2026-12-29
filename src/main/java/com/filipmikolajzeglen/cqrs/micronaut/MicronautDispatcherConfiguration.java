package com.filipmikolajzeglen.cqrs.micronaut;

import java.util.ArrayList;
import java.util.List;

import com.filipmikolajzeglen.cqrs.core.CommandHandler;
import com.filipmikolajzeglen.cqrs.core.CommandInterceptor;
import com.filipmikolajzeglen.cqrs.core.Dispatcher;
import com.filipmikolajzeglen.cqrs.core.DispatcherDecorator;
import com.filipmikolajzeglen.cqrs.core.DispatcherRegistry;
import com.filipmikolajzeglen.cqrs.core.LoggingCommandInterceptor;
import com.filipmikolajzeglen.cqrs.core.LoggingQueryInterceptor;
import com.filipmikolajzeglen.cqrs.core.QueryHandler;
import com.filipmikolajzeglen.cqrs.core.QueryInterceptor;
import io.micronaut.context.annotation.Factory;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

/**
 * Micronaut configuration for FMZ CQRS.
 * Registers the Dispatcher bean with support for CommandHandler and QueryHandler,
 * as well as logging and transactional interceptors.
 */
@Slf4j
@Factory
public class MicronautDispatcherConfiguration
{
   @Singleton
   public Dispatcher dispatcher(
         List<CommandHandler<?, ?>> commandHandlers,
         List<QueryHandler<?, ?>> queryHandlers,
         List<CommandInterceptor> commandInterceptors,
         List<QueryInterceptor> queryInterceptors)
   {
      log.info("Creating Dispatcher with: {} command handlers and {} query handlers", commandHandlers.size(),
            queryHandlers.size());

      List<CommandInterceptor> commands = new ArrayList<>();
      commands.add(new LoggingCommandInterceptor());
      commands.addAll(commandInterceptors);
      List<QueryInterceptor> queries = new ArrayList<>();
      queries.add(new LoggingQueryInterceptor());
      queries.addAll(queryInterceptors);
      return new DispatcherDecorator(new DispatcherRegistry(commandHandlers, queryHandlers), commands, queries);
   }
}
