package com.filipmikolajzeglen.cqrs.micronaut;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Objects;

import com.filipmikolajzeglen.values.ScalarCodec;
import io.micronaut.core.type.Argument;
import io.micronaut.serde.Decoder;
import io.micronaut.serde.Encoder;
import io.micronaut.serde.Serde;
import io.micronaut.serde.exceptions.SerdeException;

/** Register a concrete singleton subclass for each domain type exposed as a scalar. */
public abstract class ScalarValueSerde<V> implements Serde<V>
{
   private final ScalarCodec<V, ?> codec;

   protected ScalarValueSerde(ScalarCodec<V, ?> codec)
   {
      this.codec = Objects.requireNonNull(codec);
   }

   @Override
   public void serialize(Encoder encoder, EncoderContext context, Argument<? extends V> type, V value)
         throws IOException
   {
      switch (codec.encode(value))
      {
         case String text -> encoder.encodeString(text);
         case Boolean flag -> encoder.encodeBoolean(flag);
         case Integer number -> encoder.encodeInt(number);
         case Long number -> encoder.encodeLong(number);
         case BigInteger number -> encoder.encodeBigInteger(number);
         default -> throw new SerdeException("Unsupported scalar for " + codec.valueType().getName());
      }
   }

   @Override
   public V deserialize(Decoder decoder, DecoderContext context, Argument<? super V> type) throws IOException
   {
      try
      {
         return codec.decode(decoder.decodeArbitrary());
      }
      catch (IllegalArgumentException | ArithmeticException e)
      {
         throw new SerdeException("Invalid " + codec.valueType().getSimpleName(), e);
      }
   }
}
