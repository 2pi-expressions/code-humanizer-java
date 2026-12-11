# Code Humanizer command line

This module builds `2pih4j`, the command that checks or repairs Java files. Follow the
[command-line guide](../docs/usage.md#cli) to choose inputs and preview repairs. Run `./gradlew :cli:test` from the
[project root](../README.md) to verify the command and its [checked examples](../samples/README.md).

## Download

Choose a released Linux package, a portable archive for Linux, macOS, or Windows, or the cross-platform
JDK launcher. [Manual installation and first run](../docs/installation.md)

## Build and run

Follow the [source setup](../README.md#development-setup), then build the JVM launcher and check a Java source directory.

```sh
./gradlew :cli:installDist
cli/build/install/2pih4j/bin/2pih4j check /path/to/your/java/sources
```

Add `cli/build/install/2pih4j/bin` to your `PATH` to run `2pih4j` from any project. To build a standalone executable
with GraalVM Native Image instead:

```sh
./gradlew :cli:nativeCompile
cli/build/native/nativeCompile/2pih4j --help
```

The native executable carries javac 25 and reads Java 8 to 25 without a Java installation. The Linux
release binaries are compressed with UPX. Each operating system and processor combination needs
its own build. Run the packaged-command tests in each target environment.

Use `./gradlew :cli:allJar` to build a single runnable JAR for a JDK. The JAR, unpacked JVM launcher,
and native executable run without Gradle and read the same settings files.

```sh
./gradlew :cli:nativeProcessTest
```

GraalVM needs reachability metadata for what the command reaches dynamically: javac's message bundles, services,
and a few reflective types. It is under `src/main/resources/META-INF/native-image`, recorded by running every
command on the JVM under GraalVM's tracing agent. After a change that may reach something new, record it again,
then rebuild and test:

```sh
./gradlew :cli:nativeMetadata :cli:nativeProcessTest
```

[Build and packaging instructions](../README.md#build)
