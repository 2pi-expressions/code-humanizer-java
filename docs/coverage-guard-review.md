# Review defensive checks

Review each uncovered condition against the current control flow and measured results. The
[coverage ledger](coverage-gaps.md) identifies checks that need direct evidence, cases
covered at a different boundary, and defensive responses to impossible inputs under the
current contract. [Branch reachability](branch-reachability.md) explains the arguments for
branches that the ordinary source path cannot reach.

A parser or token invariant can justify a local defensive guard when the failure would otherwise
produce a bad edit. Make the guard's response observable in the narrowest test that can supply
the malformed input. When an immediate caller already establishes a condition, review the callers
before keeping another copy of the same check. An execution percentage alone cannot settle that choice.

## Java source model

Verify token ownership, source spans, and byte-preserving positions using real javac trees and fixtures.

### Reachable URI handler

Exercise source acquisition at the URI boundary. Keep the filesystem path and parser failure evidence separate.

## Formatting rules

Use checked inputs and expected results for complete repairs. Use focused tests to exercise defensive paths.

### Line length

Test narrow margins and the case where preserving a meaningful unit leaves a long line.

### Opening delimiters and indentation

Use nested source to check which delimiters open and close a region before changing its indentation.

### Declarations and expression grouping

Preserve the association between comments, modifiers, types, and the expressions they describe.

### Lists, whitespace and structure

Check the ownership of separators and comments before applying an edit that moves or removes them.

### Documentation and string reflow

Verify that reflow preserves comment content and the value of string literals.
