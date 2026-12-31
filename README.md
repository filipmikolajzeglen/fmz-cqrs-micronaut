# FMZ CQRS Micronaut

The `fmz-cqrs-micronaut` library provides seamless integration of the CQRS (Command Query Responsibility Segregation) pattern with Micronaut applications.

> **Note:**  
> This version is published as **unstable** because, despite no related code changes, one bean (`Dispatcher`) stopped appearing in tests. This is likely a problem with the test configuration, not the production code.

## Features

- Automatic registration of a Dispatcher supporting CommandExecutor and QueryPerformer
- Support for logging and transactional interceptors (Micronaut Transactional)
- Simple integration with Micronaut applications

## Installation

Add the dependency to your `pom.xml`:

```xml
<dependency>
  <groupId>com.filipmikolajzeglen.cqrs</groupId>
  <artifactId>fmz-cqrs-micronaut</artifactId>
  <version>1.0.6-SNAPSHOT</version>
</dependency>
```

This development version uses local snapshots. Install the matching FMZ modules locally before building a consumer.

## Important for GitHub Packages

To fetch dependencies from GitHub Packages, you **must** add the following to your `pom.xml`:

```xml
<repositories>
  <repository>
    <id>github</id>
    <url>https://maven.pkg.github.com/filipmikolajzeglen</url>
  </repository>
</repositories>
```

And for **Gradle** (in your `build.gradle`):

```groovy
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/filipmikolajzeglen")
        credentials {
            username = project.findProperty("gpr.user") ?: System.getenv("USERNAME_GITHUB")
            password = project.findProperty("gpr.key") ?: System.getenv("TOKEN_GITHUB")
        }
    }
}
```

Without this, Maven or Gradle will not be able to download dependencies from the GitHub repository.

## Quick Start

1. Annotate your main application class or configuration class with `@EnableCqrs`:

```java
@MicronautApplication
@EnableCqrs
public class MyApplication {
    public static void main(String[] args) {
        Micronaut.run(MyApplication.class, args);
    }
}
```

2. Implement `CommandExecutor.execute` for commands and `QueryPerformer.perform` for queries using the interfaces from `fmz-cqrs-core`.

## Runtime configuration

Use `fmz-cqrs-core:2.0.5-SNAPSHOT` and matching persistence artifacts. The dispatcher can run without a database.
When a `TransactionOperations` bean is present the container supplies transactional interceptors.
Commands open or join a write transaction. Standalone queries request a read-only transaction.
A nested query joins the calling command. Add application interceptors as `CommandInterceptor` or
`QueryInterceptor` beans and specify their order in the container.

The jar includes Micronaut bean definitions generated at compile time. `ApplicationContext` discovers the
dispatcher factory automatically. The four database executors and performers require an `EntityManager` bean.
`DatabaseQueryPerformer` supports full entities and `select(...).build()` reads. The optional
`.into(...)` and `.asTuple()` forms use `DatabaseProjectionQueryPerformer`.
For JDBC transactions configure a datasource, a driver and Micronaut JDBC transaction support.

## DTO assemblers

With [fmz-assemblers](https://github.com/filipmikolajzeglen/fmz-assemblers) on the application classpath,
use `@Singleton` for the input `QueryAssembler` or `CommandAssembler` and its result assembler.
The dispatcher discovers the input assembler through the executor or performer interface. Register a single
binding for the public DTO. An internal `AutonomousQuery` or `AutonomousCommand` needs no additional bean.

## Input and Choice in Micronaut

Install `com.filipmikolajzeglen:fmz-values:1.0.0-SNAPSHOT` before building locally. Micronaut discovers `InputSerde` and `ChoiceSerde` as singletons. Give `JsonMapper` a typed argument when reading a standalone value, for example `Argument.of(Choice.class, Argument.of(Input.class, Boolean.class))`.

JSON `{}` means omission or delegation, `{"value":null}` preserves explicit null, and `{"value":{"value":false}}` represents `Choice.of(Input.of(false))`. Initialize missing DTO properties to the appropriate default. See [Serde tests](src/test/groovy/com/filipmikolajzeglen/cqrs/micronaut/MicronautValuesSpec.groovy).

## Operation validation and domain JSON

A `jakarta.validation.Validator` bean activates one `ValidationInterceptor` for both commands and queries before FMZ transactions. Supply a provider that supports the constraints and value extractors you use. The integration tests use Hibernate Validator. A constraint failure raises `ConstraintViolationException`. Without a validator the dispatcher skips this check. An application-provided `ValidationInterceptor` replaces the default.

Register a concrete Serde singleton for each domain value exposed as a JSON scalar. Reuse the same `ScalarCodec` as for Jackson.

```java
import com.filipmikolajzeglen.cqrs.micronaut.ScalarValueSerde;
import com.filipmikolajzeglen.values.ScalarCodec;
import jakarta.inject.Singleton;

@Singleton
final class MinutesSerde extends ScalarValueSerde<Minutes> {
    MinutesSerde() {
        super(ScalarCodec.of(Minutes.class, Integer.class, Minutes::value, Minutes::new));
    }
}
```

The JSON value is `15`, or `{"value":15}` inside `Input<Minutes>`. Quoted and fractional numbers are invalid. See [validation tests](src/test/groovy/com/filipmikolajzeglen/cqrs/micronaut/MicronautValidationSpec.groovy).

## Documentation

- **@EnableCqrs** – annotation enabling CQRS integration in a Micronaut application.
- **MicronautDispatcherConfiguration** – configuration registering the Dispatcher and interceptors.
- **MicronautTransactionalCommandInterceptor** – transactional support for commands.
- **MicronautTransactionalQueryInterceptor** – transactional (read-only) support for queries.
