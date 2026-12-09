---
name: twopi-java-annotations
description: Use the small 2π Java source-intent annotations for import control and explicit package visibility without adding runtime behavior.
---

# 2π Java annotations

Use these annotations only to state source-level intent understood by Humanizer or the shared quality gates. They
have no runtime semantics.

Read each annotation's JavaDoc before applying it:

- `@DoNotImportNestedTypes` on a containing type keeps its nested types qualified by the containing type.
- `@DoNotImportNestedType` on one nested type prevents importing only that nested type.
- `@PackageAccess(reason = "...")` marks a deliberately package-visible declaration. Its required rationale names
  the package peers or invariant that makes `private` too narrow and, for members or nested types, makes clear why
  outside-package subclasses must not receive `protected` access. It must not paraphrase the annotation name or
  merely call the declaration internal; it is not an access-control mechanism. Compilation fails on a missing or
  blank reason.

Do not invent local look-alike annotations. Add a new annotation only when a maintained tool consumes a stable,
documented meaning that cannot be expressed clearly with standard Java or JSpecify annotations.

Changes must preserve the annotations-only artifact: no implementation-library dependency and no hidden runtime
service. Run the annotation module tests, Humanizer and the Java quality-gate fixtures after changes.
