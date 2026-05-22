# apalache-in-java

Show how Apalache IR can be used from Java.

This demo:

1. Pulls the latest Apalache GitHub release archive during the Maven build.
2. Puts the extracted `lib/apalache.jar` on the Java compiler/runtime classpath.
3. Calls `SanyImporter` from Java to parse a TLA+ specification.
4. Visits the root module definitions and prints a table of built-in TLA+ operators used by kind and operator name.

## Requirements

- JDK 25 on `PATH`
- Maven 3.8+

Check the active JDK:

```sh
java -version
javac -version
```

## Build

```sh
mvn clean compile
```

The build downloads:

```text
https://github.com/apalache-mc/apalache/releases/latest/download/apalache.tgz
```

and extracts `lib/apalache.jar` into `target/apalache/apalache.jar`.

Use `mvn clean compile` when you want Maven to fetch the current latest Apalache release again.

## Test

```sh
mvn test
```

The test suite includes a jqwik property that generates Apalache IR arithmetic expressions and checks that `(x + y) - y`
evaluates back to `x`.

## Run

Run the included sample:

```sh
mvn -q compile exec:exec
```

Run your own TLA+ file:

```sh
mvn -q compile exec:exec -Dspec=/path/to/Spec.tla
```

The Java entry point also accepts the specification path as its first argument:

```sh
java -cp "target/classes:target/apalache/apalache.jar" \
  com.github.konnov.apalache.OperatorStatsDemo examples/Operators.tla
```
