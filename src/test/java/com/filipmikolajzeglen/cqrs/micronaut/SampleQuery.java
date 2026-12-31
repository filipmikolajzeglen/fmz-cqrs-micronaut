package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.Query;
import jakarta.validation.constraints.NotBlank;

class SampleQuery extends Query<String>
{
   @NotBlank
   public final String input;

   public SampleQuery(String input)
   {
      this.input = input;
   }
}
