# Source-policy annotations

The `annotations` project exposes source policy without making user code depend on Code Humanizer.

## Coordinates

Maven `com.2pi-expressions.humanizer:twopi-humanizer-java-annotations`, package `com.twopiexpressions.humanizer.java.annotations`. The classes are Java
8 bytecode so projects on any Java 8 or newer level can use them.

## `@DoNotImportNestedTypes`

Apply this to a containing type when its member types must remain qualified through that container. Given:

```java
@DoNotImportNestedTypes
public interface Referent {
    interface Ref {
    }
}
```

a consumer imports `Referent` and writes `Referent.Ref`; it must not import `Referent.Ref` directly. The rule
covers member classes, interfaces, enums, records, and annotation interfaces, including descendants for which a
direct nested-type import would erase the intended owner qualification.

## `@DoNotImportNestedType`

Apply this to one nested type when only that member must remain owner-qualified:

```java
public interface Referent {
    @DoNotImportNestedType
    interface Ref {
    }
}
```

A consumer again writes `Referent.Ref`. Applying this annotation to a top-level type is invalid usage and should
produce a 2π Code Humanizer diagnostic once semantic recognition is implemented.

## Binary and tool contract

The two nested-type import annotations have `CLASS` retention so tools can recognize policy on compiled
dependencies. They document source import policy.

Recognition requires resolved type identity, not a matching simple annotation name. A formatter must account for
explicit nested imports, import rewrites it proposes, ambiguous simple names, same-package types, and already
qualified references. No rule recognizes the annotations yet; recognition needs semantic type resolution.

## `@PackageAccess`

Apply this to a type, annotation type, constructor, method, or field that deliberately has no Java access modifier:

```java
@PackageAccess(reason = "Parser and formatter share this lossless token carrier so neither reconstructs trivia independently.")
final class LosslessTokenCarrier {
    @PackageAccess(reason = "Parser and formatter both advance the shared cursor; outside-package subclasses must not replace its invariants.")
    void coordinate() {
    }
}
```

The required `reason` must identify the package peers or package-wide invariant that makes `private` too narrow.
Compilation fails without one: `reason` has no default, and the artifact's annotation processor refuses a blank
reason wherever it runs.
For a member or nested type, it must also make clear why the declaration is not an extension point for
outside-package subclasses and therefore must not be `protected`. Public exposure is never the assumed fallback;
it needs a separate API justification. Restating “this is package access” or “this is an implementation detail” is
not a reason. The marker distinguishes an intentional package boundary from an accidentally omitted modifier. A
source-policy checker can require it in place of a magic comment such as `/* default */`. Applying it to a
declaration carrying `public`, `protected`, or `private` is contradictory and should produce a diagnostic. Java's
annotation targets cannot express that negative modifier constraint, so source analysis enforces it.

`@PackageAccess` has `SOURCE` retention. javac and source analyzers can read the marker and its reason when
checking a declaration. The binary carries the declaration's ordinary Java access flags. Source distributions
still contain the reason, so use a rationale suitable for the people who can read that source.
