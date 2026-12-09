# Java design specifications

These documents define the implementation design behind the Java Code Humanizer. The
[`technology choice`](technology-choice.md), [`source model`](source-model.md),
[`rule engine`](rule-engine.md) and [`front ends`](front-ends.md) own the main implementation boundaries. The
remaining pages own individual layout, documentation, statistics and evaluation concerns.

Read the project [formatting contract](../formatting-contract.md) for user-visible behavior and this directory for
how that behavior is implemented and qualified.

The [changed-line design](changed-lines.md) covers baseline comparison, scoped repair passes, and full-file promotion.
The [comment reflow design](comment-reflow.md) covers how `line-length` rewraps comment prose and what it keeps.
