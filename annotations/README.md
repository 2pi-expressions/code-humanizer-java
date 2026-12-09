# The 2π Code Humanizer annotations

Use these annotations to tell readers and tools what you intend at a Java source boundary. For example, an
annotation can explain why members in the same package need to share access. See the
[annotation guide](../docs/annotations.md) to choose the declaration that fits your use case.

This dependency-light library carries source-policy annotations that libraries can publish without depending on
the 2π Code Humanizer. See [the annotation contract](../docs/annotations.md).

It provides nested-type import policy and the explicit `@PackageAccess(reason = "...")` marker for
declarations whose omission of a Java access modifier is intentional. The reason names the package peers or
package-wide invariant that makes `private` too narrow and, where applicable, why outside-package subclasses must
not receive `protected` access.

`@PackageAccess` and its reason are retained in source only. A project that uses the marker declares this
artifact on its compile-only classpath. The nested-type import policy annotations retain class-file metadata so
formatters can read their policy on dependencies.

The same artifact carries an annotation processor that fails compilation when a `@PackageAccess` reason is blank;
a missing reason already fails, since `reason` has no default. Put the artifact on the annotation processor path
(Gradle's `annotationProcessor` or the Maven Compiler Plugin's `annotationProcessorPaths`). Starting with
JDK 23, javac requires explicit configuration to run annotation processors. The 2π Java conventions configure the
processor in every source set. A build that compiles with `-Xlint:all -Werror` also needs `-Xlint:-processing`, because
javac's processing lint reports every annotation that no processor claims once any processor runs.
See the [JDK 23 annotation processing defaults](https://www.oracle.com/java/technologies/javase/23-relnote-issues.html).
