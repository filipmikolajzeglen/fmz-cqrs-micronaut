package com.filipmikolajzeglen.cqrs.micronaut;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.filipmikolajzeglen.cqrs.core.CommandExecutor;
import com.filipmikolajzeglen.cqrs.core.CommandInterceptor;
import com.filipmikolajzeglen.cqrs.core.Dispatcher;
import com.filipmikolajzeglen.cqrs.core.DispatcherDecorator;
import com.filipmikolajzeglen.cqrs.core.DispatcherRegistry;
import com.filipmikolajzeglen.cqrs.core.ExecutionContextProvider;
import com.filipmikolajzeglen.cqrs.core.ExecutionPolicy;
import com.filipmikolajzeglen.cqrs.core.LoggingCommandInterceptor;
import com.filipmikolajzeglen.cqrs.core.LoggingQueryInterceptor;
import com.filipmikolajzeglen.cqrs.core.MdcContext;
import com.filipmikolajzeglen.cqrs.core.QueryPerformer;
import com.filipmikolajzeglen.cqrs.core.QueryInterceptor;
import com.filipmikolajzeglen.cqrs.core.ValidationInterceptor;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Requires;
import io.micronaut.core.annotation.Order;
import io.micronaut.core.order.Ordered;
import jakarta.inject.Singleton;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;

/**
 * Micronaut configuration for FMZ CQRS.
 * Registers the Dispatcher bean with support for CommandExecutor and QueryPerformer,
 * as well as logging and transactional interceptors.
 */
@Slf4j
@Factory
public class MicronautDispatcherConfiguration
{
   @Singleton
   @Requires(beans = Validator.class, missingBeans = ValidationInterceptor.class)
   @Order(Ordered.HIGHEST_PRECEDENCE)
   ValidationInterceptor fmzValidationInterceptor(Validator validator)
   {
      return new ValidationInterceptor(validator);
   }

   @Singleton
   public ExecutionContextProvider executionContextProvider(Optional<MdcContext> mdc)
   {
      return new ExecutionContextProvider(mdc.orElseGet(MdcContext::of));
   }

   @Singleton
   public Dispatcher dispatcher(
         ExecutionContextProvider contexts,
         List<ExecutionPolicy> policies,
         List<CommandExecutor<?, ?>> commandExecutors,
         List<QueryPerformer<?, ?>> queryPerformers,
         List<CommandInterceptor> commandInterceptors,
         List<QueryInterceptor> queryInterceptors)
   {
      log.info("Creating Dispatcher with: {} command executors and {} query performers", commandExecutors.size(),
            queryPerformers.size());

      List<CommandInterceptor> commands = new ArrayList<>();
      commands.add(new LoggingCommandInterceptor());
      commands.addAll(commandInterceptors);
      List<QueryInterceptor> queries = new ArrayList<>();
      queries.add(new LoggingQueryInterceptor());
      queries.addAll(queryInterceptors);
      var registry = new DispatcherRegistry(commandExecutors, queryPerformers, Object::getClass, contexts, policies);
      return new DispatcherDecorator(registry, commands, queries);
   }
}
