# Natural-language examples for string reflow

This directory contains files with training examples for natural language text detection for long string literal reflow.

Each file contains related examples of a common type with `#` Markdown headings indicating subtypes. The files were formatted such that they can be machine-readable - lines that begin with `- ` (Markdown list bullet points) are followed by quoted sample text. Backticks are used to quote non-natural language samples, double quotes (`"`) are used to quote natural language text. Some double-quoted samples may use`\"` escape sequence inside to denote an embedded quote.

Note that [query examples](query-examples.md) mostly use UPPERCASE keywords but this is not mandatory --  lowercase and MiXed-CaSe are valid in many query languages.

## Corpus and fitting

The labeled examples cover [prose](simple-natural-language.md), [technical and ambiguous prose](tricky-natural-language.md),
[queries](query-examples.md), [scripts](script-examples.md), [front-end templates](web-front-end.md), and
[other embedded syntax](miscellaneous-non-natural.md). The trainer treats each sample as inert text. It decodes
escaped double quotes in prose examples and reads backtick-delimited examples as written.

Run `./gradlew :engine:trainStringReflow` from the Java Humanizer root. It uses the production feature extractor
and fits a regularized linear score on 370 examples. Every fifth example within each heading is reserved
for evaluation. The task writes `engine/build/string-reflow/ProseModel.java` and prints counts for both subsets.
The checked-in Java coefficients are compared against a fresh fit during the engine tests.

The held-out subset has 31 prose examples and 57 syntax examples. The current model accepts all 31 prose
examples and preserves all 57 syntax examples. These counts describe this corpus. The formatter also checks
independent before-and-after fixtures for exact runtime values when the same decoded text has different Java
source spellings.
[Composed string fixture](../../../samples/expected/string-reflow-composed/RecomposedStrings.java)
