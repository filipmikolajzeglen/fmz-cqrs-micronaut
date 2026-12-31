# FMZ CQRS Micronaut

[English](README.md) · **Polski**

Wstrzyknij `Dispatcher`, aby wykonywać komendy i zapytania. Adapter odnajduje beany `CommandExecutor` i `QueryPerformer` oraz dodaje logowanie. Walidacja, transakcje i dostęp do bazy zależą od beanów dostępnych w aplikacji.

## Instalacja

```xml
<dependency>
  <groupId>com.filipmikolajzeglen.cqrs</groupId>
  <artifactId>fmz-cqrs-micronaut</artifactId>
  <version>1.0.6-SNAPSHOT</version>
</dependency>
```

Użyj Javy 21 i `com.filipmikolajzeglen:fmz-parent:2.0.4`. Przy lokalnych wersjach SNAPSHOT zainstaluj najpierw zależności przez `mvn clean install`. Jeśli korzystasz z GitHub Packages, skonfiguruj dane dostępowe poza projektem. W adresie wskaż właściciela i repozytorium publikujące pakiet. Poniższe przykłady pokazują konfigurację Mavena i Gradle.

```xml
<repositories>
  <repository>
    <id>github</id>
    <url>https://maven.pkg.github.com/filipmikolajzeglen/fmz-cqrs-micronaut</url>
  </repository>
</repositories>
```

```groovy
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/filipmikolajzeglen/fmz-cqrs-micronaut")
        credentials {
            username = project.findProperty("gpr.user") ?: System.getenv("USERNAME_GITHUB")
            password = project.findProperty("gpr.key") ?: System.getenv("TOKEN_GITHUB")
        }
    }
}
```

Przed zbudowaniem adaptera zainstaluj `com.filipmikolajzeglen:fmz-values:1.0.0-SNAPSHOT` oraz core i persistence (`2.0.5-SNAPSHOT`). Dispatcher działa również bez bazy.

## Rejestracja operacji

```java
@EnableCqrs
public class MyApplication {
    public static void main(String[] args) {
        Micronaut.run(MyApplication.class, args);
    }
}
```

Oznacz executor lub performer przez `@Singleton`. Dla komend zaimplementuj `execute`, a dla zapytań `perform`. Operacja autonomiczna zawiera własną metodę. Przy korzystaniu z [fmz-assemblers](https://github.com/filipmikolajzeglen/fmz-assemblers) zarejestruj `QueryAssembler` lub `CommandAssembler` i wstrzyknij assembler wyniku. Assembler wejścia jest publicznym performerem lub executorem. Wystarczy jedno powiązanie na DTO.

```java
var first = dispatcher.perform(query, ResultStrategy.cursor(20));
if (first.hasNext()) {
    var next = dispatcher.perform(query, ResultStrategy.cursor(20, first.getNextCursor()));
    if (next.hasPrevious()) {
        var back = dispatcher.perform(query, ResultStrategy.cursor(20, next.getPreviousCursor()));
    }
}
```

## Transakcje i JPA

Bean `TransactionOperations` włącza oba interceptory transakcyjne. Komenda rozpoczyna transakcję zapisu lub dołącza do trwającej. Samodzielne zapytanie żąda trybu tylko do odczytu. Zapytanie zagnieżdżone korzysta z transakcji wywołującej komendy. Każde wywołanie przechodzi przez interceptory. Awaria zewnętrznej komendy może więc wycofać zmiany operacji wewnętrznych. Bez menedżera FMZ nie otwiera transakcji. Rejestruj własne beany `CommandInterceptor` lub `QueryInterceptor` z określoną kolejnością.

JAR zawiera definicje beanów generowane podczas kompilacji. `ApplicationContext` automatycznie odnajduje fabrykę dispatchera. Operacje bazodanowe wymagają beana `EntityManager`. Do transakcji JDBC skonfiguruj źródło danych, sterownik i obsługę transakcji JDBC w Micronaucie.


Adapter rejestruje executory dla `DatabaseCommand` i `DatabaseSuperCommand`. `DatabaseQueryPerformer` pobiera pełne encje lub kolumny wybrane przez `select(...).build()`. `DatabaseProjectionQueryPerformer` obsługuje `into(...)` i `asTuple()`. Oba performery obsługują poprzednią i następną stronę kursorową.

## Walidacja i JSON

Bean `jakarta.validation.Validator` włącza jeden `ValidationInterceptor` przed interceptorami transakcyjnymi FMZ. Naruszenie reguły powoduje `ConstraintViolationException`. Własny interceptor tego typu zastępuje domyślny. Bez walidatora dispatcher pomija ten krok. Testy wykorzystują Hibernate Validator i ekstraktory wartości FMZ.

Micronaut wykrywa singletony `InputSerde` i `ChoiceSerde`. Dla samodzielnych wartości przekaż do `JsonMapper` informację o typie, np. `Argument.of(Choice.class, Argument.of(Input.class, Boolean.class))`. Dla każdego VO reprezentowanego pojedynczą wartością JSON zarejestruj konkretny singleton Serde. Ten sam `ScalarCodec` możesz wykorzystać z Jacksonem.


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

Brakujące właściwości inicjalizuj przez `Input.omitted()` lub `Choice.useDefault()`. JSON `{}` oznacza pominięcie lub delegację, `{"value":null}` przekazuje null, a `{"value":false}` przekazuje false. Sam null oznacza brak kontenera. `Minutes` ma postać `15`, a `Input<Minutes>` postać `{"value":15}`. Liczby w cudzysłowie oraz ułamki są odrzucane.

## Testy

[MicronautTransactionsSpec](src/test/groovy/com/filipmikolajzeglen/cqrs/micronaut/MicronautTransactionsSpec.groovy) · [MicronautValidationSpec](src/test/groovy/com/filipmikolajzeglen/cqrs/micronaut/MicronautValidationSpec.groovy) · [MicronautValuesSpec](src/test/groovy/com/filipmikolajzeglen/cqrs/micronaut/MicronautValuesSpec.groovy)
