package com.filipmikolajzeglen.cqrs.micronaut;

import com.filipmikolajzeglen.cqrs.core.event.Event;
import com.filipmikolajzeglen.cqrs.core.event.EventTopic;
import io.micronaut.serde.annotation.Serdeable;

@Serdeable
@EventTopic("created.v1")
public record CreatedEvent(String label) implements Event
{
}
