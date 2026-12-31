package com.filipmikolajzeglen.cqrs.micronaut;

import java.io.IOException;

import com.filipmikolajzeglen.cqrs.core.event.Event;
import com.filipmikolajzeglen.cqrs.persistence.event.EventCodec;
import io.micronaut.json.JsonMapper;

record MicronautEventCodec(JsonMapper mapper) implements EventCodec
{
   @Override
   public String encode(Event event) throws IOException
   {
      return mapper.writeValueAsString(event);
   }

   @Override
   public <E extends Event> E decode(String payload, Class<E> eventType) throws IOException
   {
      return mapper.readValue(payload, eventType);
   }
}
