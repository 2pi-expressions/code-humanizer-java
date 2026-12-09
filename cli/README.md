# Code Humanizer command line

This module builds `2pih4j`, the command that checks or repairs Java files. Follow the
[command-line guide](../docs/usage.md#cli) to choose inputs and preview repairs. Run `./gradlew :cli:test` from the
[project root](../README.md) to verify the command and its [checked examples](../samples/README.md).

## Download

Open **Assets** on the [Releases page](https://github.com/2pi-expressions/code-humanizer-java/releases).
Choose the file matching your OS and processor. `x86_64` identifies Intel and AMD 64-bit processors.
`arm64` identifies Apple Silicon and ARM64 Linux processors.

| Platform | Architectures | Downloads |
| --- | --- | --- |
| Linux | x86-64, ARM64 | `.tar.gz`, `.deb`, `.rpm`, or Arch `.pkg.tar.zst` |
| macOS | Intel, Apple Silicon | ZIP or `2pih4j.rb` cask for a Homebrew tap |
| Windows | x86-64 | Portable ZIP containing `2pih4j.exe` |
| JVM | Any platform with Java 17 or later | `jvm-any.zip` |

Native archives run without a Java installation. Linux packages install `2pih4j` on your path and
target glibc 2.35 or newer. Use `apt install ./FILE.deb`, `dnf install ./FILE.rpm`, or
`pacman -U ./FILE.pkg.tar.zst` with your usual administrator privileges. Extract the complete Windows ZIP
before running `2pih4j.exe`. It includes the Visual C++ runtime DLLs used by the command.
[Application-local Windows runtime files](https://learn.microsoft.com/en-us/cpp/windows/redistributing-visual-cpp-files)

The Homebrew cask selects the right macOS ZIP and verifies its checksum. Add it to your tap to
install the CLI from Homebrew. You can verify any package or ZIP against `SHA256SUMS` on the same
release. [Homebrew taps](https://docs.brew.sh/How-to-Create-and-Maintain-a-Tap)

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

The native executable needs no Java installation: it carries javac 25 and reads Java 8 to 25. It is optimized for
size and compressed with UPX. GraalVM builds it for the operating system and processor it runs on, so each
platform needs its own build. The native launcher has been built and tested on Linux x86-64.
Run the packaged-command tests in each target environment.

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
