# Java source model

This module reads Java source into a tree with the information needed to write the original text back. Start
here if a rule needs to locate tokens, comments, or the whitespace between them. The
[technology design](../docs/specs/technology-choice.md) explains how the model uses javac.
Run `./gradlew :syntax:test` from the [project root](../README.md) after changing source reading.
