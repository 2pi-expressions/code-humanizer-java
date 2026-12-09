---
name: humanizer-java
description: Check and repair Java source layout with the 2π Code Humanizer while preserving valid human-authored layout and meaningful alignment.
---

# 2π Code Humanizer for Java

Use Humanizer for every maintained 2π Java edit. It repairs violated rules; it does not mechanically normalize
every valid human choice.

Read `docs/usage.md` in this project and the [formatting contract](../../docs/formatting-contract.md).

## Workflow

1. When humans edit the code or multiple agents or developers can edit concurrently, prefer
   `./gradlew humanizerRepair --changed=head --full-on=never` from the owning Gradle root. The CLI equivalent is
   `2pih4j repair --changed=head --full-on=never <files>`. Use `--changed=index` to repair only changes since
   staging. If a repair needs surrounding lines, use `--spillover=minimal` and review the added lines.
2. Review the diff; formatting is still a semantic code review concern.
3. Run `./gradlew humanizerCheck` with the same scope and the ordinary project `check` task.
4. If a diagnostic cannot be repaired safely, fix the source deliberately; do not disable the rule only to clear
   the gate.

When the project is edited entirely by AI agents and declares merge conflicts unconcerning, run whole-file
`./gradlew humanizerRepair --reformat --changed=all` or `2pih4j format --changed=all <files>` after every Java edit.
Record the project's chosen workflow in `AGENTS.md` or its equivalent.

Preserve useful numeric, table and key/value alignment. Not all indentation is semantic nesting. Do not reflow a
valid surrounding layout merely because another valid layout exists. Code examples embedded in documentation must
remain exact extracts of mechanically compiled/checked example sources.

Repair rewraps a comment line that is too long between words (`comment-reflow`, `auto` by default) and keeps lines
that fit. When a finding says the comment text is not rewrapped, follow its `fix` line: code examples, commented-out
code, tables, block tags and directives are shortened by hand.
