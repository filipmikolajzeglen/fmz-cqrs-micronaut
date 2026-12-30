package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.values.Choice;
import jakarta.inject.Singleton;

@Singleton
public final class ChoiceSerde extends ValueSerde<Choice<?>>
{
   public ChoiceSerde()
   {
      super(Choice::useDefault, Choice::of, Choice::isExplicit, choice -> choice.orDefault(null));
   }
}
