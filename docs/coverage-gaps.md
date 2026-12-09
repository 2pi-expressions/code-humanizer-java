# Java Humanizer coverage gaps

Standard assertion-backed coverage includes isolated rule unit tests, other unit and component tests, checked Java
examples, and end-to-end tests of the assembled CLI and Gradle consumer builds. The generated report names the
underlying suites. The isolated-rule gate requires complete branch coverage for each declared implementation
scope from that rule's own recording. [Isolated rule tests](harness-guide.md#test-one-rule)
The [harness guide](harness-guide.md#coverage) explains how to regenerate both reports.
See the 2π coverage standard for the coverage target and disposition rules.

## Measured production coverage

The isolated gate verifies 18 of the 45 standard rule IDs. These scopes exercise all 486 of their
rule-level branch counts, including helpers verified independently under more than one rule. The overall
table records standard assertion-backed coverage for the entire implementation. The generated report supplies a row per
uncovered method, with its JVM signature, source coordinate, covered lines and branches, and applicable
disposition. A disposition row can group multiple outcomes. The companion
`missed-branch-lines.md` gives the missed count at each source line, grouped by production area, and checks
that these counts account for the JaCoCo package totals.
Annotation declarations have no executable lines or branches. The generated report shows progress toward zero
missed branches alongside the raw totals. It lists exclusions by source location and identifies assertion failures
and unexpected defensive executions.
[Report workflow](harness-guide.md#coverage)

| Production area | Raw line coverage | Raw branch coverage | Branches missed toward target |
| --- | ---: | ---: | ---: |
| Annotations | 0/0 (—) | 0/0 (—) | 0 |
| Java source model | 1420/1426 (99.6%) | 605/608 (99.5%) | 0 |
| Repair engine | 1158/1158 (100.0%) | 591/591 (100.0%) | 0 |
| Formatting rules | 4914/4977 (98.7%) | 4313/4447 (97.0%) | 0 |
| CLI and shared runner | 1139/1144 (99.6%) | 813/814 (99.9%) | 0 |
| Gradle plugin | 432/442 (97.7%) | 117/118 (99.2%) | 1 |
| Conformance tools | 1729/1731 (99.9%) | 958/975 (98.3%) | 0 |
| **All production modules** | 10792/10878 (99.2%) | 7397/7553 (97.9%) | **1** |

## Partial-detection coverage

The table records the last complete Core, Small, and Extended partial-detection run. Ordinary corpus repair checks
reparsing, canonical syntax, comments, literals, changed-region confinement, and idempotence. The stress passes check for
declines, failed repairs, unstable output, and findings that still claim to be repairable. Exact formatting and
diagnostic assertions are recorded in the assertion-backed report. [Coverage commands](harness-guide.md#coverage)

| Production area | Line coverage | Branch coverage |
| --- | ---: | ---: |
| Annotations | 0/0 (—) | 0/0 (—) |
| Java source model | 1324/1419 (93.3%) | 508/608 (83.6%) |
| Repair engine | 763/1115 (68.4%) | 317/579 (54.7%) |
| Formatting rules | 4009/4283 (93.6%) | 3387/3961 (85.5%) |
| CLI and shared runner | 164/1139 (14.4%) | 74/806 (9.2%) |
| Gradle plugin | 0/442 (0.0%) | 0/118 (0.0%) |
| Conformance tools | 1426/1732 (82.3%) | 688/984 (69.9%) |
| **All production modules** | 7686/10130 (75.9%) | 4974/7056 (70.5%) |

### Corpus sources

Core uses the following source sets in its identity, syntax, repair, and stress passes.

| Core source project or module | Release | Source profile |
| --- | --- | --- |
| Gson | 2.15.0 | Two spaces, JSON parsing and reflection |
| Commons IO | 2.22.0 | Four spaces, file and stream utilities |
| Netty Buffer | 4.2.21.Final | Four spaces, buffer APIs and implementations |
| JUnit Jupiter API | 6.1.3 | Tabs, records and text blocks |
| [Jetty Util](https://central.sonatype.com/artifact/org.eclipse.jetty/jetty-util/12.1.15) | 12.1.15 | 187 Java files, four spaces, opening braces on their own line |
| JavaParser | 3.28.2 | Four spaces, CRLF files and non-ASCII text |
| Humanizer self corpus | Current checkout | Maintained Java implementation and test source trees |
| Java feature corpus | Current checkout | Small language-feature samples maintained with the harness |

The Small tier uses the following pinned source artifacts. The selected
releases span JPMS, concurrency, fluent builders, parser state machines, native interfaces, and library APIs.
Small uses two-, three-, and four-space configurations and tabs. Java source levels range from 8 to 25. Exact pins,
source levels, and continuation settings are recorded in the [corpus manifest](../conformance/corpus.txt).

| Small source project or module | Release | License | Source profile |
| --- | --- | --- | --- |
| [ASM](https://central.sonatype.com/artifact/org.ow2.asm/asm/9.11.1) | 9.11.1 | BSD-3-Clause | Two spaces, bytecode tables and visitors |
| [CommonMark for Java](https://central.sonatype.com/artifact/org.commonmark/commonmark/0.33.0) | 0.33.0 | BSD-2-Clause | Four spaces, Markdown parser and visitor interfaces |
| [Commons CSV](https://github.com/apache/commons-csv) | 1.14.1 | Apache-2.0 | Four spaces, parsers and builders |
| [Helidon Common](https://github.com/helidon-io/helidon) | 4.4.0 | Apache-2.0 | Four spaces, Java 21 framework utilities |
| [HikariCP](https://github.com/brettwooldridge/HikariCP) | 7.1.0 | Apache-2.0 | Three spaces, connection pool and concurrent state |
| [Java JWT](https://central.sonatype.com/artifact/com.auth0/java-jwt/4.6.2) | 4.6.2 | MIT | Four spaces, security API and nested builders |
| [JCTools Core](https://github.com/JCTools/JCTools) | 4.0.7 | Apache-2.0 | Four spaces, concurrent queue implementations |
| [Jimfs](https://github.com/google/jimfs) | 1.3.2 | Apache-2.0 | Two spaces, filesystem providers |
| [JLine Reader](https://github.com/jline/jline3) | 4.7.1 | BSD-3-Clause | Four spaces, terminal reader and state-machines |
| [Jooby Netty](https://github.com/jooby-project/jooby) | 4.6.0 | Apache-2.0 | Two spaces, event-driven HTTP integration |
| [JOpt Simple](https://github.com/jopt-simple/jopt-simple/blob/master/LICENSE.txt) | 5.0.4 | MIT | Four spaces, CLI parsing and fluent configuration |
| [JSpecify](https://github.com/jspecify/jspecify/blob/main/LICENSE) | 1.0.0 | Apache-2.0 | Two spaces, annotations and JPMS metadata |
| [jsoup](https://central.sonatype.com/artifact/org.jsoup/jsoup/1.24.1) | 1.24.1 | MIT | Four spaces, HTML parsing and DOM |
| [minimal-json](https://github.com/ralfstx/minimal-json) | 0.9.5 | MIT | Two spaces, JSON tree model and parser |
| [nanojson](https://github.com/mmastrac/nanojson) | 1.10 | MIT or Apache-2.0 | Tabs, JSON parser and writer |
| [RgxGen](https://central.sonatype.com/artifact/com.github.curious-odd-man/rgxgen/3.1) | 3.1 | Apache-2.0 | Four-space profile, regex tree and generator |
| [RoaringBitmap](https://central.sonatype.com/artifact/org.roaringbitmap/RoaringBitmap/1.6.30) | 1.6.30 | Apache-2.0 | Two-space profile, numeric data structures |
| [Semver4j](https://central.sonatype.com/artifact/org.semver4j/semver4j/6.1.0) | 6.1.0 | MIT | Four spaces, Java 21 version rules |
| [SLF4J API](https://www.slf4j.org/license.html) | 2.0.17 | MIT | Four spaces, logging facades |
| [Snappy Java](https://central.sonatype.com/artifact/org.xerial.snappy/snappy-java/1.1.10.12) | 1.1.10.12 | Apache-2.0 | Four spaces, compression and native bindings |
| [tinylog API](https://tinylog.org/) | 2.8.1 | Apache-2.0 | Tabs, logging and lazy arguments |
| [Typesafe Config](https://central.sonatype.com/artifact/com.typesafe/config/1.4.10) | 1.4.10 | Apache-2.0 | Four spaces, configuration grammar and object model |

Small also includes a comment-stripped copy of nanojson and decompiled output from obfuscated minimal-json. All
four Small passes used the same 1,206 Java inputs. Ordinary repair reported zero declines, hard failures, or
invariant discrepancies. The compacted-input, alternate-layout, and expanded-Javadoc passes each reported zero
stress defects. [Transformation tools and checks](harness-guide.md#small-corpus-sources)

Core's identity, syntax, repair, and stress passes each used 1,689 inputs. Its calibration suite also measures
detectors on deliberately changed inputs. The seeded mutation run reported 48 discrepancies, and the separate
`move-eol-comments` calibration reported one comment-order discrepancy in the Java feature sample `Comments.java`.
[Core calibration tasks](harness-guide.md#runs)

### Extended sources

The Extended detector selection runs ordinary repair on 12,641 Java files, including 6,238 from Hibernate and
611 from Guava. The run reported zero declines, hard failures, or invariant discrepancies. Its 2,225-file
fixed-width pass selects the two OpenJDK entries, Guava, Caffeine, Protocol
Buffers, HttpClient, and Commons Compress. The pass uses a 44-column limit and expanded Javadoc tags and
reported zero stress defects.
The complete tier and its parser and indentation profiles are in the [corpus manifest](../conformance/corpus.txt).

| Extended source project or module | Release | License or selected component notice |
| --- | --- | --- |
| [Hibernate ORM](https://github.com/hibernate/hibernate-orm/blob/main/LICENSE.txt) | 7.4.16.Final | Apache-2.0 |
| [Guava](https://github.com/google/guava/blob/master/LICENSE) | 33.8.0-jre | Apache-2.0 |
| [Commons Lang](https://github.com/apache/commons-lang/blob/master/LICENSE.txt) | 3.22.0 | Apache-2.0 |
| [Spring Core](https://github.com/spring-projects/spring-framework/blob/main/LICENSE.txt) | 7.0.10 | Apache-2.0 |
| [Eclipse Collections](https://github.com/eclipse-collections/eclipse-collections/blob/master/LICENSE-EDL-1.0.txt) | 13.0.0 | EPL-1.0 or EDL-1.0 |
| [Jackson Core](https://github.com/FasterXML/jackson-core/blob/2.x/LICENSE) | 2.23.0 | Apache-2.0 |
| [ANTLR runtime](https://github.com/antlr/antlr4/blob/master/LICENSE.txt) | 4.13.2 | BSD-3-Clause |
| [Caffeine](https://github.com/ben-manes/caffeine/blob/master/LICENSE) | 3.2.3 | Apache-2.0 |
| [Byte Buddy](https://github.com/raphw/byte-buddy/blob/master/LICENSE) | 1.18.4 | Apache-2.0 |
| [Protocol Buffers Java](https://github.com/protocolbuffers/protobuf/blob/main/LICENSE) | 4.33.1 | BSD-3-Clause |
| [Apache HttpClient](https://github.com/apache/httpcomponents-client/blob/master/LICENSE.txt) | 5.5.1 | Apache-2.0 |
| [Commons Compress](https://github.com/apache/commons-compress/blob/master/LICENSE.txt) | 1.28.0 | Apache-2.0 |
| [OpenJDK JLine sources](https://github.com/openjdk/jdk/blob/6c48f4ed707bf0b15f9b6098de30db8aae6fa40f/src/jdk.internal.le/share/legal/jline.md) | OpenJDK 25 GA | BSD-3-Clause, 16 explicitly licensed Java files |
| [OpenJDK Xerces sources](https://github.com/openjdk/jdk/blob/6c48f4ed707bf0b15f9b6098de30db8aae6fa40f/src/java.xml/share/legal/xerces.md) | OpenJDK 25 GA | Apache-2.0, 12 explicitly licensed Java files |

Each selected OpenJDK file has a permissive notice in its own header. The file and upstream legal notice
are pinned by SHA-256. [OpenJDK file selection](../conformance/openjdk-25.txt)

The curated sample detectors use 38 Java inputs that also have exact assertions in separate test runs.
They run at 38 and 72 columns with all rules under the alternate layout settings, then with the isolated
line-length rule under the documentation settings. These passes reported zero defects under the
termination, reparsing, and idempotence checks. [Curated sample inputs](../conformance/directed-fixtures.txt)

Core, Small, and Extended repair report zero hard failures and zero discrepancies. The separate calibration
runs report one comment-order discrepancy from the comment-moving transform and 48 discrepancies from the
deliberate mutation transform.

Corpus repair checks original literal spellings with reflow explicitly off. Corpus stress uses the default
automatic mode. The assertion-backed suite tests the classifier, exact formatting, preservation of existing text
blocks, and equivalence of compiled original and converted values across physical source line endings.
[Explicit reflow fixtures](../samples/input/string-literal-reflow/) · [Automatic reflow fixtures](../samples/input/string-reflow-auto/) · [Constant string reflow](specs/long-lines.md#constant-string-reflow)

## Gap legend

The **classification** names the kind of outcome and the **action** identifies the evidence or review it needs.
A method may contain more than one kind of outcome. The notes identify each one where that changes the next step.

| Action | Meaning |
| --- | --- |
| Add test | Add a case with an explicit expected result for a reachable outcome. |
| Improve test | Extend an existing scenario to exercise the missing outcome or strengthen what the test asserts. |
| Test invariant | Exercise the producer that guarantees the condition with assertions enabled. Valid inputs leave the assertion’s failure path unexecuted. |
| Retain defensive guard | Keep the response to an identified abnormal or future input. The note explains the current input boundary and what a focused test could exercise. |
| Test invariant and guard | The same method has an assertion failure and a defensive fallback. The note identifies the guarantee to test and the distinct input that could exercise the fallback. |
| Investigate reachability | Find an execution witness or derive why the conditions cannot occur. Reachability is open. |
| Verified by process test | A named process test observes the behavior directly through its exit result. |
| Exercised in calibration | The named calibration recording exercised the outcome on matching production bytecode. Its execution belongs to the calibration suite’s coverage. |
| Remove code | Mark an unused helper or a locally impossible outcome for separate removal review. Keep it in the measured denominator while it remains in production. |
| Wait for stabilization | Name what must stabilize and the condition for revisiting the test. |

An invariant assertion’s failure and a defensive fallback are distinct. A test can take a fallback by supplying
the abnormal input the code is designed to handle. An assertion failure means that a producer or caller broke an
internal guarantee. In that case the ordinary oracle checks the producer, while JaCoCo still counts the possible
failure. An already executed path can also be missing from the standard recording. `PackagedCliTest` and
`ConformanceMainTest` verify the exit statuses of separate command processes even though the terminating
instruction never reaches a later JaCoCo probe.
[Branch reachability](branch-reachability.md) · [Defensive and dead code review](coverage-guard-review.md)

## Open dispositions

Each entry applies to the uncovered methods in that class unless a method has its own row. The scope,
input, and expected result identify the next evidence to add. Format rules use source-to-source tests
that compare the result and preserve the intended syntax.

For a branch the standard pipeline rarely reaches, identify which earlier rules can change the relevant source
and compare the pass sequence with those rules isolated. The rule-order fixtures check two such interactions.
List placement removes an overflow before the line-length rule can repair it. Javadoc shaping fixes malformed
margins and moves a closing delimiter off a tag line before the tag-layout rule reads that section. The tests
also try alternate orders, assert the exact source and any remaining finding, and require a stable second pass.
[Rule-order fixtures](../engine/src/test/fixtures/rule-order/) · [Test method](harness-guide.md#testing-rule-order)

Prioritize reachable branches that could alter an expression, declaration scope, or comment attachment, followed
by branches that could decline valid source or abort a repair. Preserve the measured count for guards even when
their remaining outcome requires an inconsistent compiler tree or a different JDK.

The source model supplies facts that rules can rely on. A disallowed outcome can be removed once the
caller and model construction make it impossible. Where code must respond to inconsistent input, exercise
the guard at that boundary with real parsed objects.

- **Closing markers.** Multiline blocks that open on one physical line are nested. Their outermost block
  closes last, and another opener follows it on the same line. Blocks closed on one line and opened on
  different lines always have an opening-line transition. If the transition is unobstructed, it produces
  an edit. Translated line terminators can still obstruct the edit. [Marker fixtures](../samples/input/isolated-markers-close-together/)
- **Semicolons.** The gap parser builds each owner's token list from the tokens assigned to that owner.
  An enum-owned semicolon is therefore present in the list. The first is its constant delimiter. A stray
  semicolon supplied to the line predicate is itself a significant token, and a comment's token value
  includes its opening marker. [Semicolon fixtures](../samples/input/isolated-stray-semicolon/)
  · [Token ownership](../syntax/src/main/java/com/twopiexpressions/humanizer/java/syntax/GapParser.java)
- **Operator lines and bracing.** The parsed binary, conditional, and instanceof forms have an operator
  between written operands. A nonempty statement ending in a semicolon has a token before the semicolon.
  A statement in a braced block has a further significant token, at least the block's closing brace.
  [Operator fixtures](../samples/input/isolated-operator-line/) · [Bracing fixtures](../samples/input/bracing-compound-statement-bodies/)
- **Token roles and spacing.** Braces, parentheses, and square brackets have delimiter roles in the grammar.
  Dots, member-reference separators, `@`, and varargs markers have fixed punctuation roles. The role still
  distinguishes `&` or `|` in a type from the same symbol in a binary expression.
  [Spacing fixture](../samples/input/spacing-by-token-role/) · [Gap grammar](../syntax/src/main/java/com/twopiexpressions/humanizer/java/syntax/Grammars.java)
- **Source positions and delimiter checks.** The repair layout loop stops before using EOF as a nonzero
  line start. Tests also give the span builder a shorter source than the tree describes and the layout
  an inconsistent sequence of real delimiters. Both tests assert the specific boundary behavior.
  [Span guard test](../syntax/src/test/java/com/twopiexpressions/humanizer/java/syntax/SelfCheckTest.java)
  · [Delimiter guard test](../engine/src/test/java/com/twopiexpressions/humanizer/java/engine/LayoutTest.java)
- **Grammar lookups.** Explicit member-reference type arguments, array initializers, and permitted types
  are queried after their opening punctuation or keyword has matched. The parent of a positioned,
  non-root element is assigned during span construction. Array and annotation ancestors terminate at
  the compilation unit if they have no nearer enclosing construct.
  [Grammar tests](../syntax/src/test/java/com/twopiexpressions/humanizer/java/syntax/GrammarsTest.java)

### CLI and shared runner

`CommandBoundaryTest`, `GitBaselineTest`, `SkillInstallTest` and `PackagedCliTest` exercise every branch outcome of
this area. The remaining rows track missed instructions in guards and an observed process exit.

| Class or method | Classification | Action | Justification and next step |
| --- | --- | --- | --- |
| `com.twopiexpressions.humanizer.java.cli.Runner#write` | Defensive guard | Retain defensive guard | A run reads every file before it writes any, and refuses two names for one file before reading, so only another process changing a file between the read and the write reaches the refusal to overwrite it. The command tests cannot interleave a second process with one run. |
| `com.twopiexpressions.humanizer.java.cli.Runner#requireDistinctFiles` | Platform branch | Cannot exercise | Linux and macOS file systems give every file a key that hard links share. Only a file system without file keys, such as FAT or NTFS through Java, takes the branch that compares real paths instead. |
| `com.twopiexpressions.humanizer.java.cli.Runner#requireReportApart` | Environment branch | Cannot exercise | When no settings file is given and none is found above the working directory, there is no settings file to protect. The in-process command tests run inside this repository, where its settings file is always found, and the packaged command tests write no report. |
| `com.twopiexpressions.humanizer.java.cli.Runner#sameFile` | Defensive guard | Retain defensive guard | `validateOutput` compares only an existing target with inputs whose real paths it has resolved. A file removed or made unreadable between those checks would exercise the I/O failure, which the command reports as a usage error. The method has no branches. |
| `com.twopiexpressions.humanizer.java.cli.Main#lambda$commandLine$1` | Defensive guard | Retain defensive guard | The command's failure handler gives every I/O failure the usage status, as the wrong-argument and checked I/O cases that tests reach show. Only `Runner#sameFile`, above, raises an unchecked I/O failure, when a file disappears between two of its checks, and no test can remove a file in that instant. |
| `com.twopiexpressions.humanizer.java.cli.Main#main` | Observed process exit | Verified by process test | `PackagedCliTest.returnsProcessStatusForDiagnosticsAndUsageErrors` checks statuses 3 and 2 from the assembled command. `System.exit` terminates before the enclosing method can reach a JaCoCo exit probe. The method has six missed instructions and no branches. |
| `com.twopiexpressions.humanizer.java.cli.Skill#appendExample` | Invariant and defensive guard | Test invariant and guard | The fixed example uses Java 8 syntax and every accepted source level reads it. `CommandBoundaryTest` shows that javac rejects an unknown level before reading. No supported setting makes the example's repair fail, so the catch that omits the example stays unexecuted. |

### Java source model

JaCoCo records three missed branches on three source lines. One belongs to `Grammars#isConstantNew` and two
belong to `Spans.2#group`. The other rows below track missed instructions and add zero missed branches.
[Branch reachability](branch-reachability.md#java-source-model)

| Class or method | Classification | Action | Justification and next step |
| --- | --- | --- | --- |
| `com.twopiexpressions.humanizer.java.syntax.Grammars#isConstantNew` | Invariant assertion | Test invariant | `Spans.nest` gives every positioned nonroot tree a parent before grammar matching. Assert the parent on a real nested tree at the source-model boundary. [Guard review](coverage-guard-review.md#java-source-model) |
| `com.twopiexpressions.humanizer.java.syntax.Grammars#reflect` | Defensive guard | Retain defensive guard | The public javac tree accessors are accessible and return normally for accepted inputs. An alternate tree provider that throws from an accessor would exercise the wrapped invocation failure. A missing accessor takes the separately tested ordinary lookup path. |
| `com.twopiexpressions.humanizer.java.syntax.Spans.2#group` | Defensive guard | Retain defensive guard | The qualified javac supplies a shared terminal type. A compiler tree that omits a later type or gives it a distinct terminal node can exercise preservation of the starting offsets. Withholding source positions alone does not change these tree identities. [Guard review](coverage-guard-review.md#java-source-model) |
| `com.twopiexpressions.humanizer.java.syntax.JavacReader#parseAt` | Defensive guard | Retain defensive guard | The standard parse reads an in-memory character sequence. A compiler task reporting checked I/O failure would exercise propagation as `UncheckedIOException`. A syntax-error fixture exercises diagnostics instead. |

### Formatting rules

The branch analysis records the reachability proofs and the fixtures that exercise boundary cases. The
disposition rows also explain missed instructions. [Formatting-rule reachability](branch-reachability.md#formatting-rules)

| Class or method | Classification | Action | Justification and next step |
| --- | --- | --- | --- |
| `com.twopiexpressions.humanizer.java.engine.rules.Parentheses.SiteScanner` | Defensive guard | Retain defensive guard | Accepted javac trees give written statements and values indexed spans, and the grammar establishes anchors and terminators. An alternate source model with a missing boundary should leave the expression unwrapped. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#collectAnnotations` | Defensive guard | Retain defensive guard | A written multiline annotation has a successor. A changed source representation that ends at the annotation must avoid a next-token edit or a finding based on a nonexistent neighboring token. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#rank` | Defensive guard | Retain defensive guard | The admission and ordering tables currently agree on modifier spellings. If a spelling is added without an ordering entry, the fallback gives it the final rank. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#hasBracketsAfter` | Defensive guard | Retain defensive guard | A written name has a successor, and dimension annotations normally have their own owner. If either representation changes, test that dimension annotations retain their attachment. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#nameToken` | Defensive guard | Retain defensive guard | The grammar normally supplies an indexed variable name, including the unnamed variable’s underscore. If a changed span triggers the first-token fallback, check the consuming edit before accepting it. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#importSeparation` | Defensive guard | Retain defensive guard | The current compiler indexes the final written import. If its span disappears, keep the import boundary intact. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#modifierOrder` | Defensive guard | Retain defensive guard | Adjacent modifiers have a single owner in the current grammar. A future grammar that supplies adjacent, differently owned modifiers should still sort each run independently. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#isModifier` | Defensive guard | Retain defensive guard | The modifiers grammar assigns the modifier role to its keywords. A token with another role in that span must remain outside the ordering run. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#checkGroup` | Defensive guard | Retain defensive guard | A variable with a written dimension has a type. Without a positioned type end, the rule reports the finding without inserting brackets. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#bracketsAfter` | Defensive guard | Retain defensive guard | A positioned name has a successor and the grammar pairs its dimension brackets. A malformed or truncated pair must be left in place. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#separateType` | Invariant assertion | Test invariant | The comment lookup stops at the final import's significant terminator. Check the comment's attachment with an import followed by documented type. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#splitEdits` | Defensive guard | Retain defensive guard | An accepted shared declaration supplies its separator and terminator. A missing comma stops splitting. A missing semicolon stops the trailing-comment lookup. An admitted partial declarator would need an exact edit-safety test. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#move` | Invariant assertion | Test invariant | When ordered overloads occupy separate lines, the earlier line is terminated and the later member cannot start on line one. The later member’s separate EOF guard is exercised by the overload-at-eof fixture. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations#importEntries` | Invariant and defensive guard | Test invariant and guard | Parser acceptance guarantees a target after `import module`, which the assertion records. A changed compiler or partial model that drops an import span or token boundary should leave the import block intact. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.Declarations.2` | Defensive guard | Retain defensive guard | The current parse phase positions every written method. A tree that supplies an unpositioned or generated method must keep it out of written overload ordering. [Guard review](coverage-guard-review.md#declarations-and-expression-grouping) |
| `com.twopiexpressions.humanizer.java.engine.rules.KeyValuePairs` | Defensive guard | Retain defensive guard | The list factory and javac agree on argument count, ownership, and separators. A disagreement must prevent pair layout on unrelated or incomplete elements. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.KeyValuePairs.PairList#suffix` | Defensive guard | Retain defensive guard | Only a comma or closer follows the final pair value today. A new separator should remain outside the pair’s comma width and be preserved. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#lists` | Invariant and defensive guard | Test invariant and guard | The layout pairs the opener and closer from the same token sequence. An unexpected separator with no preceding item is a distinct case and must not manufacture a list element. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#collect` | Defensive guard | Retain defensive guard | Span nesting normally separates siblings. A source representation with overlapping siblings would have to refuse the statement split. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#isItem` | Invariant and defensive guard | Test invariant and guard | The statement walker supplies children, so an item has a parent. A compiler that exposes a bare annotation or pattern directly under a statement container must preserve its attachment. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#oneLineBodyAllowed` | Invariant assertion | Test invariant | The unit starts at or before the body opener. A same-sequence traversal therefore reaches that line before exhausting the tokens. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#inDeclarationAnnotation` | Invariant assertion | Test invariant | Span nesting gives the positioned annotation a parent. Exercise its ownership through declaration-annotation fixtures. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#typeList` | Defensive guard | Retain defensive guard | The qualified javac returns empty lists for absent clauses. A missing list or unverified keyword or separator must not anchor a new list edit. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#enumConstants` | Invariant and defensive guard | Test invariant and guard | The token index guarantees enum ownership. A compiler that includes a comma in a constant span, or supplies incomplete opener or successor positions, needs an exact test of the list boundary. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#trailingCommas` | Defensive guard | Retain defensive guard | The builder supplies the closer after the last element and any comma. A truncated list should retain its original punctuation. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#takesTrailingComma` | Defensive guard | Retain defensive guard | The current brace-led lists are arrays and enum constants. Additional brace syntax must keep its own Java restrictions on trailing commas. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Lists#oneLineBraces` | Invariant and defensive guard | Test invariant and guard | The token index guarantees each marker's owner. A changed grammar that supplies an unrecognized brace role or missing mate should leave the body unexpanded. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Blocks#collectMembers` | Defensive guard | Retain defensive guard | The parse phase indexes source members. A generated member without a span should contribute no vertical-separation edit. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Blocks#lastLineOfUnit` | Invariant assertion | Test invariant | Paragraph collection supplies positioned units. The ancestry walk stops before the compilation unit can become the paragraph's unit. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Blocks#onlyMarkers` | Invariant assertion | Test invariant | The caller supplies a code-bearing line followed by the paragraph. The token scan starts on that line and cannot exhaust the file before it reaches the paragraph. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Blocks#separation` | Invariant assertion | Test invariant | The rule queues an after-paragraph edit only when there is a following physical line. The EOF fixture exercises this eligibility decision. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Whitespace#inAnnotation` | Defensive guard | Retain defensive guard | javac tags annotations on dimensions as type uses. A compiler supplying a declaration-kind annotation there should still leave the space before the marker. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Whitespace#place` | Defensive guard | Retain defensive guard | An ordinary brace or nonempty index pair has a recognized owner. A new delimiter owner must remain outside the configured spacing until its syntax is supported. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Whitespace#forbiddenBetween` | Defensive guard | Retain defensive guard | A postfix tree normally owns its operator token. If it acquires a nonoperator token, the spacing rule should preserve the gap. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.JavadocBlockTags.Section#signatureEnd` | Defensive guard | Retain defensive guard | The offset tests cover all seven parameter and since outcomes. A recognized `@see` with an empty reference list needs an alternate documentation tree and should produce no edit. [Guard review](coverage-guard-review.md#documentation-and-string-reflow) |
| `com.twopiexpressions.humanizer.java.engine.rules.JavadocBlockTags.Section#blankMarginBetween` | Defensive guard | Retain defensive guard | Parsed tag ranges arrive in source order. Overlapping or reversed ranges from a documentation provider should prevent rewriting the gap. [Guard review](coverage-guard-review.md#documentation-and-string-reflow) |
| `com.twopiexpressions.humanizer.java.engine.rules.Structure#typeList` | Defensive guard | Retain defensive guard | The qualified javac returns an empty permits list when the clause is absent. A different compiler tree may report null and should leave ordinary placement available. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Structure#place` | Invariant assertion | Test invariant | The source model assigns owners to significant tokens and the containment predicate stops at the root. Exercise those relationships at model construction and layout. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Structure#pseudo` | Invariant and defensive guard | Test invariant and guard | A contained element has a parent, which the assertion records. A changed grammar might also put a child other than the actual statement under a label. That child should keep its own placement. [Guard review](coverage-guard-review.md#lists-whitespace-and-structure) |
| `com.twopiexpressions.humanizer.java.engine.rules.Javadoc#alignMarkdown` | Defensive guard | Retain defensive guard | The lexer normally supplies one Markdown documentation token per line. If a provider groups several lines, the indentation rule must avoid using an offset internal to a token. [Guard review](coverage-guard-review.md#documentation-and-string-reflow) |
| `com.twopiexpressions.humanizer.java.engine.rules.Javadoc#docText` | Invariant assertion | Test invariant | `docComment` admits only block comments long enough to contain both delimiters. Check short literals at that filter. [Guard review](coverage-guard-review.md#documentation-and-string-reflow) |
| `com.twopiexpressions.humanizer.java.engine.rules.Javadoc#recordComponents` | Defensive guard | Retain defensive guard | Accepted record headers have indexed names and paired delimiters. A missing or inconsistent header should prevent tag diagnostics based on unverified component names. [Guard review](coverage-guard-review.md#documentation-and-string-reflow) |
| `com.twopiexpressions.humanizer.java.engine.rules.Continuations` | Defensive guard | Retain defensive guard | The source grammar supplies a verified opener and its introducer and restricts the delimiter before a bare initializer. A new opener, token role, or adjacent pair should be tested with the join rule isolated. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Continuations#beginsStatement` | Invariant and defensive guard | Test invariant and guard | Span nesting gives each block a parent. A future grammar validating standalone initializers in record, interface, or annotation-type bodies should preserve those blocks' start. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Continuations#spreadTypeListBraces` | Defensive guard | Retain defensive guard | A written type clause normally supplies a nonempty list and recognized boundary. An empty list, missing successor, or mismatched brace role must leave the brace in place. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#<init>` | Invariant assertion | Test invariant | A positioned anchor is part of the token sequence on its physical line. The first significant token cannot follow the anchor. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#levelOperators` | Invariant assertion | Test invariant | Operator registration requires an earlier operand on the same line. An operator selected for a break therefore follows that line's first token. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#keepLiteralWithNextTerm` | Invariant and defensive guard | Test invariant and guard | Registration fixes the earlier literal on the operator’s line. A missing successor on an incomplete operand also suppresses fusion with the following term. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#wrapOperand` | Invariant assertion | Test invariant | Operator discovery indexes the parent of each supported operator before the wrapping walk. Exercise nested operators through the width fixtures. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#needsBlankBefore` | Invariant assertion | Test invariant | Layout construction rejects unmatched opening markers. Exercise the malformed-pair refusal at the producer. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#laterLinesFit` | Invariant assertion | Test invariant | Every later code line comes after its opener. The common token index supplies a significant predecessor for that line. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#annotationRunEnd` | Defensive guard | Retain defensive guard | A written declaration follows its modifier annotations. Missing declaration metadata must not produce a candidate join. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#laterAnnotations` | Invariant and defensive guard | Test invariant and guard | The caller supplies a code-bearing line outside any multiline token. A partial declaration with no successor should keep only the annotation boundaries already found. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#spanEdits` | Invariant assertion | Test invariant | The accepted clause reaches its header or body boundary in the same sequence that supplies the first type token. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#widest` | Invariant assertion | Test invariant | Code-only width uses a line whose code was established by the caller. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis.WidthScan` | Invariant assertion | Test invariant | A type-list keyword or comma, a list opener or separator, and a run of declaration annotations each have a significant successor, so a segment never starts past the line's last token. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#spanLead` | Invariant and defensive guard | Test invariant and guard | The caller supplies a code-bearing line. An incomplete clause with no successor or with a brace before the first type should produce no type-list plan. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#moveComment` | Invariant and defensive guard | Test invariant and guard | A last-token opener cannot share its line with the closer. A separate fallback keeps a usable anchor if an unexpected leading comma lacks a predecessor. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis.BodyFinder` | Invariant assertion | Test invariant | The traversal records an outer body before a nested body ending on the same line. The only missed branch is that invariant's failure. Check nested body order on valid source. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.LongLines.Analysis#trailingCommentEnd` | Invariant assertion | Test invariant | A significant boundary follows every accepted body. The only missed branch is that invariant's failure. Check trailing comments on valid source. [Guard review](coverage-guard-review.md#line-length) |
| `com.twopiexpressions.humanizer.java.engine.rules.StringLiteralReflow.Candidates` | Defensive guard | Retain defensive guard | The qualified parser gives these expressions positions. A compiler that supplies an unpositioned expression should leave its text alone and still process positioned candidates. [Guard review](coverage-guard-review.md#documentation-and-string-reflow) |
| `com.twopiexpressions.humanizer.java.engine.rules.CommentReflow#unit` | Invariant assertion | Test invariant | `LongLines` asks only about long lines without code, and exempts the lines inside a text block. The lexer gives each Markdown documentation line its own token, so such a line starts inside a block comment or holds a line comment after its indentation. The comment reflow samples exercise both on valid source. |
| `com.twopiexpressions.humanizer.java.engine.rules.CommentedCode#parses` | Defensive guard | Retain defensive guard | javac parses the wrapped comment text from an in-memory source, so the parse reports no I/O failure. A compiler task that did would exercise propagation as `UncheckedIOException`, as for `JavacReader#parseAt`. `CommentedCodeTest` covers every parse outcome and the verdict cache. |
| `com.twopiexpressions.humanizer.java.engine.rules.StringLiteralReflow.Encoded#softCut` | Invariant assertion | Test invariant | The grapheme index records the row end. Exercise the index producer with Unicode clusters and embedded terminators. [Guard review](coverage-guard-review.md#documentation-and-string-reflow) |
| `com.twopiexpressions.humanizer.java.engine.rules.Indentation#<init>` | Invariant and defensive guard | Test invariant and guard | A first-token closer follows its opener's line. The rule separately keeps a real closer out of pseudo-block alignment if placement ever associates those concepts. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Indentation#isStructural` | Invariant and defensive guard | Test invariant and guard | The caller finds the earlier start of a continuation unit. A new brace owner or differently placed while token must still satisfy the owner checks before structural indentation. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Indentation#endsDeclarationAnnotation` | Invariant assertion | Test invariant | The positioned annotation has a parent through span nesting. Assert annotation ownership in declaration fixtures. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Indentation#aligned` | Invariant assertion | Test invariant | The scan starts on an earlier code line and has a later continuation token. The shared token sequence therefore cannot end before the earlier line boundary. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Indentation#holdsOneUnit` | Invariant and defensive guard | Test invariant and guard | A unit after a last-token opener is in a multiline block. An incomplete pair with missing content neighbors must not qualify for single-unit indentation. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Indentation#isDeclaration` | Defensive guard | Retain defensive guard | Ordinary annotations have a positioned modifiers owner. A compiler or grammar that supplies a direct type declaration annotation should still keep the following declaration at its structural indentation. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |
| `com.twopiexpressions.humanizer.java.engine.rules.Indentation#isStatementBody` | Defensive guard | Retain defensive guard | The grammar uses known brace owners and parents each body. A new owner or root-like body should follow the conservative indentation reference rather than infer an expression. [Guard review](coverage-guard-review.md#opening-delimiters-and-indentation) |

### Gradle plugin

| Class or method | Classification | Action | Justification and next step |
| --- | --- | --- | --- |
| `com.twopiexpressions.humanizer.java.gradle.HumanizerInfo#show` | Defensive guard | Retain defensive guard | The plugin registers this task type only for init, help, rules, settings and version, and the tests run each. A build that registers it with another command gets an error rather than silent output. |
| `com.twopiexpressions.humanizer.java.gradle.HumanizerStatistics#measure` | Defensive guard | Retain defensive guard | The worker writes the report before the task prints it. A report removed or made unreadable in between would exercise the I/O failure. The method's two branches are covered. |
| `com.twopiexpressions.humanizer.java.gradle.HumanizerTask` | Defensive guard | Retain defensive guard | `run`, `print`, `usesExternalBaseline` and `engineClasspath` miss only their I/O and class-location failures. The worker writes the summary and report the task reads. Gradle fingerprints the settings file before it evaluates the up-to-date specs, and it loads the plugin's classes from valid file locations. Every branch of these methods is covered. |
| `com.twopiexpressions.humanizer.java.gradle.TwoPiHumanizerPlugin#lambda$selectedSources$2` | Defensive guard | Retain defensive guard | On POSIX file systems every absolute path has the root `/`, so the fallback for a source on another file-system root is reachable only on Windows, for a source on another drive. This suite runs no Windows consumer build. `excludesBuildOutputBelowASourceDirectoryRootedAtTheProject` covers the other three outcomes. |

### Conformance tools

| Class or method | Classification | Action | Justification and next step |
| --- | --- | --- | --- |
| `com.twopiexpressions.humanizer.java.conformance.invariant.LexerCrossCheck.1` | Invariant assertion | Test invariant | javac's parser gives every identifier and literal a start; only the identifier it adds for an enum constant's implicit constructor call has no end. `LexerCrossCheckTest` reaches every other outcome with deliberately mismatched comment lists. |
| `com.twopiexpressions.humanizer.java.conformance.invariant.LexerCrossCheck.2` | Invariant assertion | Test invariant | javac attaches a written documentation comment only to a positioned declaration. `LexerCrossCheckTest` covers matching, missing, differing and later documentation comments. |
| `com.twopiexpressions.humanizer.java.conformance.invariant.CanonicalTree` | Invariant assertion | Test invariant | javac 25 stores no null list element, drops semicolons among members, and positions every literal. A probe of javac 25 trees confirmed the member and module representation. `CanonicalTreeTest` covers imports, module directives and literal suffixes. |
| `com.twopiexpressions.humanizer.java.conformance.invariant.Invariants#lambda$checkComments$0` | Defensive guard | Retain defensive guard | The output-side report runs only when the harness lexer disagrees with javac on a transform's output, which no known input does. `InvariantsTest` exercises the same report on the input with a deliberately mismatched tree, and `LexerCrossCheckTest` exercises the detector. |
| `com.twopiexpressions.humanizer.java.conformance.invariant.Confinement#matches` | Invariant assertion | Test invariant | The callers pass 0, an advancing cursor, or a tail start that `violation` has checked. `ConfinementTest` covers outputs too short for the untouched head. |
| `com.twopiexpressions.humanizer.java.conformance.run.ConformanceMain#main` | Observed process exit | Verified by process test | `ConformanceMainTest.theSeparateCommandExitsWithTheRunsStatus` checks statuses 0 and 1, and a refused entry, from separate JVMs. `System.exit` terminates before the method can reach a JaCoCo exit probe. The method has no branches. |
| `com.twopiexpressions.humanizer.java.conformance.transform.InsertBraces.1#brace` | Invariant assertion | Test invariant | Every visited body is present and positioned in a file javac parsed without errors. `InsertBracesTest` covers braced, labeled, nested and empty bodies. |
| `com.twopiexpressions.humanizer.java.conformance.transform.Mutate` | Invariant assertion | Test invariant | Every mutation changes the text, a uniform text's first line has a terminator, parsed operands have positions around their operator, and the selected kinds have starts. `MutateTest` covers each skipped candidate, including a Unicode-escaped operator and the enum constant identifier without an end. |
| `com.twopiexpressions.humanizer.java.conformance.transform.MoveEolComments#rewrite` | Invariant assertion | Test invariant | The line holds code before the comment, so neither scan can pass it. `MoveEolCommentsTest` covers continued block comments and text blocks, tabs, and lines without a terminator. |
