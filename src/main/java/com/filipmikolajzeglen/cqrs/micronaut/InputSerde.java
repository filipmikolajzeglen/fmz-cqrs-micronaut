package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.values.Input;
import jakarta.inject.Singleton;

@Singleton
public final class InputSerde extends ValueSerde<Input<?>>
{
   public InputSerde()
   {
      super(Input::omitted, Input::of, Input::isSupplied, Input::get);
   }
}
