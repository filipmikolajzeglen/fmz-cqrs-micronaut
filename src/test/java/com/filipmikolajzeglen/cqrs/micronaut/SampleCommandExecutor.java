package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.CommandExecutor;
import jakarta.inject.Singleton;

@Singleton
class SampleCommandExecutor implements CommandExecutor<SampleCommand, String>
{
   @Override
   public String execute(SampleCommand command)
   {
      return "Handled command: " + command.input;
   }
}
