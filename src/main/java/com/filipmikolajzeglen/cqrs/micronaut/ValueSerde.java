package com.filipmikolajzeglen.cqrs.micronaut;

import java.io.IOException;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import io.micronaut.core.type.Argument;
import io.micronaut.serde.Decoder;
import io.micronaut.serde.Encoder;
import io.micronaut.serde.Serde;
import io.micronaut.serde.exceptions.SerdeException;

/** Preserve omission and explicit null using the same envelope as the FMZ Jackson module. */
abstract class ValueSerde<T> implements Serde<T>
{
   private final Supplier<T> empty;
   private final Function<Object, T> present;
   private final Predicate<T> isPresent;
   private final Function<T, ?> value;

   ValueSerde(Supplier<T> empty, Function<Object, T> present, Predicate<T> isPresent, Function<T, ?> value)
   {
      this.empty = empty;
      this.present = present;
      this.isPresent = isPresent;
      this.value = value;
   }

   @Override
   public boolean isEmpty(EncoderContext context, T wrapper)
   {
      return wrapper == null || !isPresent.test(wrapper);
   }

   @Override
   public void serialize(Encoder encoder, EncoderContext context, Argument<? extends T> type, T wrapper)
         throws IOException
   {
      var object = encoder.encodeObject(type);
      if (isPresent.test(wrapper))
      {
         object.encodeKey("value");
         Object item = value.apply(wrapper);
         if (item == null)
         {
            object.encodeNull();
         }
         else
         {
            Argument<?> argument = type.getFirstTypeVariable().orElse(Argument.OBJECT_ARGUMENT);
            if (argument.getType() == Object.class)
            {
               argument = Argument.of(item.getClass());
            }
            write(object, context, argument, item);
         }
      }
      object.finishStructure();
   }

   private <V> void write(Encoder encoder, EncoderContext context, Argument<V> type, Object item) throws IOException
   {
      context.findSerializer(type).createSpecific(context, type).serialize(encoder, context, type, type.getType().cast(item));
   }

   @Override
   public T deserialize(Decoder decoder, DecoderContext context, Argument<? super T> type) throws IOException
   {
      var object = decoder.decodeObject(type);
      String key = object.decodeKey();
      if (key == null)
      {
         object.finishStructure();
         return empty.get();
      }
      if (!"value".equals(key))
      {
         throw new SerdeException("Expected 'value'");
      }
      var content = type.getFirstTypeVariable().orElse(Argument.OBJECT_ARGUMENT);
      Object item = object.decodeNull() ? null : read(object, context, content);
      if (object.decodeKey() != null)
      {
         throw new SerdeException("Only one 'value' field is allowed");
      }
      object.finishStructure();
      return present.apply(item);
   }

   private <V> V read(Decoder decoder, DecoderContext context, Argument<V> type) throws IOException
   {
      return context.findDeserializer(type).createSpecific(context, type).deserialize(decoder, context, type);
   }
}
