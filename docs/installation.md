<!--
SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
SPDX-License-Identifier: Apache-2.0
-->

# Install the `2pih4j` command

For package-managed installation and updates, add the [2π Expressions package feed](https://github.com/2pi-expressions/packages)
for APT, DNF, pacman, Homebrew, or Scoop. The steps below use individual downloads.

Open a [GitHub release](https://github.com/2pi-expressions/code-humanizer-java/releases) and expand
**Assets**. The native `2pih4j-…` downloads run without a separate Java installation. The
GitHub-generated **Source code** ZIP and tarball are for building from source.

| Platform | Match the filename to your computer |
| --- | --- |
| Linux | Run `uname -m`. Choose `linux-x86_64` for `x86_64` or `linux-arm64` for `aarch64`. |
| macOS | Open **Apple menu → About This Mac**. Choose `macos-arm64` for an Apple chip or `macos-x86_64` for Intel. |
| Windows | Open **Settings → System → About** and check **System type**. The portable ZIP is `windows-x86_64`. |

Save [the release checksum file](#verify-the-download) with the package or archive if you want to check it before running it.

## Linux

The Linux downloads use glibc 2.35 or newer. Run `getconf GNU_LIBC_VERSION` to check your system.
For an older glibc or a musl distribution such as Alpine, use the [JDK launcher](#jdk-launcher) on a
JDK for your distribution.

For a system-wide install, download the package for your distribution. Open a terminal in the download
directory and substitute the actual filename for `FILE` in the command.

| Distribution | Package extension | Command |
| --- | --- | --- |
| Debian, Ubuntu, and derivatives | `.deb` | `sudo apt install ./FILE.deb` |
| Fedora and compatible RPM-based distributions | `.rpm` | `sudo dnf install ./FILE.rpm` |
| Arch Linux and compatible distributions | `.pkg.tar.zst` | `sudo pacman -U ./FILE.pkg.tar.zst` |

After installation, run `2pih4j --version`. To run without administrator access, download the `.tar.gz`,
extract it with `tar -xzf FILE.tar.gz`, and run `./2pih4j/2pih4j --version` from the directory where you extracted it.

## macOS

Download the `native-macos-….zip` for your processor. Double-click the ZIP in Finder or run
`unzip FILE.zip`. From the directory containing the extracted `2pih4j` folder, run:

```sh
./2pih4j/2pih4j --version
```

If macOS blocks your download, verify its checksum and follow Apple's instructions for opening a download
you trust. [Apple's guide to opening apps safely](https://support.apple.com/en-us/102445)

The release provides `2pih4j.rb` for use in a Homebrew tap. The ZIP above is the direct download route.
[Homebrew tap documentation](https://docs.brew.sh/How-to-Create-and-Maintain-a-Tap)

## Windows

Download the `native-windows-x86_64.zip`. In File Explorer, right-click the ZIP and choose **Extract All**.
Open PowerShell in the extraction destination and run:

```powershell
.\2pih4j\2pih4j.exe --version
```

Keep `2pih4j.exe` in the extracted folder with its supplied Visual C++ DLLs.

## JDK launcher

Download `jvm-any.zip` to run the command on your own JDK 17 or newer. Humanizer uses `javac` to
read source, so choose a JDK that supports the newest Java source version you want to check.
Extract the ZIP and open a terminal in the top-level `2pih4j-…` folder. Run `./bin/2pih4j --version`
on Linux or macOS, or `.\bin\2pih4j.bat --version` in PowerShell. Keep `bin` and `lib` together.

## Verify the download

Put `SHA256SUMS` from the same release next to the downloaded file. On Linux, run
`sha256sum --ignore-missing --check SHA256SUMS`. On macOS, run `shasum -a 256 FILE`. In PowerShell,
run `Get-FileHash -Path .\FILE -Algorithm SHA256`. For the latter two commands, substitute the filename
and compare the result with the matching line in `SHA256SUMS`.

## Try a check

Run `2pih4j check path/to/Example.java` on a Java file of your choice. If you extracted an archive,
use the launcher path from your platform's instructions in place of `2pih4j`. The check reports the
number of files and findings and leaves your source as written. For previews, apply options, and
Gradle integration, see the [usage guide](usage.md).
