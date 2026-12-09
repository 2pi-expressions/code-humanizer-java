# Technology choice

This is the one document that explains how the 2π Code Humanizer reads Java source and why. The designs of the checks and
repairs do not depend on it, and do not discuss it.

## Requirements

- **Single files.** A file is formatted alone, without the other files of its project and without a class path.
- **Declines.** Fewer than 1 in 10,000 real project files may be declined, and the aim is none.
- **Fidelity.** Text that a repair does not change keeps its exact bytes.
- **Range.** Every Java version from 8 to 25.
- **Dependencies.** No second parser library with defects of its own.

## Decision

The 2π Code Humanizer reads source with javac's parser, `JavacTask.parse()`, through its public Tree API. It reads the text
between javac's positions itself: whitespace, comments, and the delimiters and keywords that javac keeps no
position for. The [source model design](source-model.md) describes how. Repairs are edits of
the original text at token boundaries, so text that is not edited is never printed again.

## Alternatives

**JavaParser 3.13.** It does not read the newer Java syntax.

**OpenRewrite.** A probe ran OpenRewrite on JDK 25 against the same gates and corpus.
- **What it did well.** It met every gate for the files it accepted: it printed them back exactly, gave exact
  positions, supported narrow edits with explicit whitespace, and attributed annotations by type.
- **Declines.** It declined more real files than the gates allow because of printing bugs, such as a type annotation
  on varargs, a tab in Javadoc text, or `import module`, even after its trees were repaired after parsing.
- **Code read as whitespace.** Printing back is not proof of a correct tree. It held some code as whitespace and still
  printed the file back exactly. Examples are a receiver parameter that is a method's only parameter, and a `;`
  between top-level classes.
- **Parse history.** Its results depended on what the same parser had parsed before, and it kept javac's state from
  every file it parsed.
- **Cost.** It reached javac's internals through a reloading class loader, with a bridge per Java version, and it had
  no source-level option. It brought many dependencies, and a run took many times as long as reading alone.

**Substitution before parsing.** Replacing troublesome constructs with stand-ins before parsing was rejected. A fixed
stand-in can collide with a name in the file, and one that never occurs in the file may not compile as the original
does.

## Evidence for javac

- **Coverage.** javac parses every corpus file alone, at level 25 and without a class path.
- **Positions.** The text between javac's elements is simple to read, and named quirks cover the places where javac's
  positions are surprising.
- **The gates.** The source model passed all of them and declines no corpus file.
- **Same results as the probe.** Its repair of missing braces gave the same bytes as the probe's on every file both
  accepted, and its checker the same findings.

The probe's code and evidence are in the Git history.
