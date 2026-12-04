# Installation

This guide walks you through building and running ATIC. The project is a Maven multi-module build.

## Prerequisites

- **Java 17 or higher** — ATIC is built with Java and requires a JDK
- **Maven** — for building the project

## Building the Server

### Full Build

To build all projects:

```bash
mvn install
```

To skip the JUnit test cases:

```bash
mvn install -DskipTests
```

### Building the Executable JAR

To get the executable `atic.jar` which contains the server component:

```bash
mvn install -DskipTests -Pdeploy -pl atic-server -am
```

You will find the file under `atic-server/target/atic.jar`.

## Starting the Server

Set the required environment variable and run the JAR:

```bash
export JWT_SECRET="my-secret"
java -jar atic.jar
```

By default, the server runs at `http://127.0.0.1:6583`.

## CLI Arguments and Configuration

You can start the server with `--help` to see possible CLI arguments:

```bash
java -jar atic.jar --help
```

Configuration can be specified in three ways, in order of precedence:

1. **CLI arguments** — highest priority
2. **Environment variables** — prefix each option with `ATIC_` and use underscores instead of dots (e.g., `ATIC_INSTANCE_NAME`)
3. **`atic.toml` file** — located in the working directory

The configuration system uses TOML format.

## Next Steps

After starting the server, see the [Configuration](./configuration.md) page for available options and the [Usage](#usage) section of the README for API examples.
