package com.filipmikolajzeglen.cqrs.micronaut;

import java.util.List;

import com.filipmikolajzeglen.cqrs.core.*;
import com.filipmikolajzeglen.security.*;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;

/** Opt in with an application-owned ClientSettings bean. */
@Factory
@Requires(classes = ClientSettings.class, beans = ClientSettings.class)
public class MicronautClientSecurityConfiguration
{
   @Singleton
   @Bean(preDestroy = "close")
   ClientSecurity fmzClientSecurity(ClientSettings settings, List<CommandExecutor<?, ?>> commands,
         List<QueryPerformer<?, ?>> queries)
   {
      return ClientSecurity.start(settings, commands, queries, Object::getClass);
   }

   @Singleton
   ClientApi fmzClientApi(Dispatcher dispatcher, ClientSecurity security)
   {
      return new ClientApi(dispatcher, security);
   }
}
