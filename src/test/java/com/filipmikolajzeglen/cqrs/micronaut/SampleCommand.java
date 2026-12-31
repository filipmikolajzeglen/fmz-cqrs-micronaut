package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.Command;
import jakarta.validation.constraints.NotBlank;

class SampleCommand extends Command<String>
{
   @NotBlank
   final String input;

   SampleCommand(String input)
   {
      this.input = input;
   }
}
