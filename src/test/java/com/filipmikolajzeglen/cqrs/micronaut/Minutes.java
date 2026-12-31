package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.values.InvalidValueException;
import com.filipmikolajzeglen.values.ScalarCodec;
import jakarta.inject.Singleton;

record Minutes(int value)
{
   Minutes
   {
      if (value <= 0)
      {
         throw new InvalidValueException("minutes.positive", "Expected positive minutes");
      }
   }

   @Singleton
   static final class MinutesSerde extends ScalarValueSerde<Minutes>
   {
      MinutesSerde()
      {
         super(ScalarCodec.of(Minutes.class, Integer.class, Minutes::value, Minutes::new));
      }
   }
}
