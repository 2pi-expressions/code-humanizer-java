// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.Explanations;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import java.util.List;
import java.util.Locale;

/**
 * Writes the result of a run for its reader. The text form is for people and agents reading a terminal: each finding
 * with its place, what is wrong, why the rule exists, and what to do. The JSON form, one object per line, is for tools
 * and agents that parse the result; it carries the same explanation in fields.
 */
public final class Reports {

    /**
     * Not instantiable: static members only.
     */
    private Reports() {
        // Static members only.
    }

    /**
     * The text report, in javac's form, so that editors, build tools, and agents that read javac's diagnostics read
     * these too. Each finding is a warning, {@code path:line: warning: [rule] message}, followed by the source line, a
     * caret under the finding's column, and, unless brief, a {@code why:} and a {@code fix:} line, indented as javac
     * indents a diagnostic's details. A file that could not be read as Java is an error at the line javac names. The
     * report ends, as javac's output does, with the number of errors and warnings, then a one-line summary.
     *
     * @param result the run's result
     * @param brief whether to leave out each finding's explanation, for readers who know the rules
     * @param repairHint how the reader repairs what is repairable, such as {@code run 2pih4j repair}
     *
     * @return the report, ending with a line terminator
     */
    public static String text(Runner.Result result, boolean brief, String repairHint) {
        StringBuilder out = new StringBuilder();
        int errors = 0;
        int warnings = 0;
        for (Runner.FileResult file : result.files()) {
            String path = file.input().display();
            if (file.declined() != null) {
                Outcome.Diagnostic diagnostic = file.diagnostic();
                int line = diagnostic == null ? 1 : diagnostic.line();
                String detail = diagnostic == null ? file.declined() : diagnostic.message();
                boolean parserDefect = detail.startsWith("layer defect: ");
                String message = (
                    parserDefect ? "Code Humanizer could not read this Java construct. Please report this as a bug."
                    : detail
                );
                out.append(path).append(':').append(line).append(": error: ").append(message).append('\n');
                if (diagnostic != null && diagnostic.sourceLine() != null) {
                    out.append(diagnostic.sourceLine()).append('\n').append(
                        caret(diagnostic.sourceLine(), diagnostic.column())
                    ).append(
                        '\n'
                    );
                }
                if (!brief) {
                    out.append("  note: skipped checking and repairing this file\n");
                    if (parserDefect) {
                        out.append("  detail: ").append(detail).append('\n');
                    }
                }
                errors++;
            }
            if (file.failure() != null) {
                out.append(path).append(":1: error: [repair] repair failed, so the file is unchanged: ").append(
                    file.failure()
                ).append(
                    '\n'
                );
                out.append("  note: this is a defect of the 2pi Code Humanizer; please report it with the file\n");
                errors++;
            }
            String[] lines = file.text() == null ? new String[0] : file.text().split("\r\n|\r|\n", -1);
            for (Finding finding : file.findings()) {
                out.append(path).append(':').append(finding.line()).append(": warning: [").append(
                    finding.rule()
                ).append(
                    "] "
                )
                .append(finding.message()).append('\n');

                if (finding.line() - 1 < lines.length) {
                    String source = lines[finding.line() - 1];
                    out.append(source).append('\n').append(caret(source, finding.column())).append('\n');
                }
                if (!brief) {
                    Explanations.Explanation explanation = Explanations.of(finding);
                    out.append("  why: ").append(explanation.rationale()).append('\n');
                    out.append("  fix: ").append(explanation.fix());
                    if (finding.repairable()) {
                        out.append(" Repair does this: ").append(repairHint).append('.');
                    }
                    out.append('\n');
                }
                warnings++;
            }
        }
        if (errors > 0) {
            out.append(errors).append(errors == 1 ? " error" : " errors").append('\n');
        }
        if (warnings > 0) {
            out.append(warnings).append(warnings == 1 ? " warning" : " warnings").append('\n');
        }
        out.append(summary(result)).append('\n');
        return out.toString();
    }

    /**
     * The line under a source line that points at a column with a caret, keeping the source's tabs so that the caret
     * lands under the right character whatever the reader's tab width, as javac does.
     *
     * @param source the source line
     * @param column the 1-based column, a tab counting as one
     *
     * @return the caret line
     */
    static String caret(String source, int column) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < column - 1 && i < source.length(); i++) {
            out.append(source.charAt(i) == '\t' ? '\t' : ' ');
        }
        return out.append('^').toString();
    }

    /**
     * The one-line summary of a run, named after the command that ran: {@code check}, {@code repair}, or
     * {@code format}.
     *
     * @param result the run's result
     *
     * @return the summary, without a line terminator
     */
    public static String summary(Runner.Result result) {
        int files = result.files().size();
        StringBuilder out = (
            new StringBuilder("2pih4j ").append(result.mode().name().toLowerCase(Locale.ROOT)).append(": ")
            .append(files).append(files == 1 ? " file" : " files").append(", maximum line length ").append(
                result.maxLineLength()
            )
        );
        if (result.mode() != Runner.Mode.CHECK) {
            out.append(", ").append(result.changed()).append(" repaired");
        }
        int findings = result.findings();
        out.append(", ").append(findings).append(findings == 1 ? " finding" : " findings");
        if (result.mode() != Runner.Mode.CHECK) {
            out.append(" left");
        } else if (findings > 0) {
            out.append(" (").append(result.repairable()).append(" repairable)");
        }
        if (result.declined() > 0) {
            out.append(", ").append(result.declined()).append(" not read");
        }
        if (result.failed() > 0) {
            out.append(", ").append(result.failed()).append(" failed");
        }
        return out.append('.').toString();
    }

    /**
     * The JSON report: one object per line for each finding, decline, failure, and repaired file, then a summary
     * object. Each finding object has {@code file}, {@code line}, {@code column}, {@code rule}, {@code message},
     * {@code repairable}, {@code why}, and {@code fix}.
     *
     * @param result the run's result
     *
     * @return the report, each line ending with a line terminator
     */
    public static String json(Runner.Result result) {
        StringBuilder out = new StringBuilder();
        for (Runner.FileResult file : result.files()) {
            String path = file.input().display();
            if (file.declined() != null) {
                out.append("{\"type\":\"declined\",\"file\":").append(quote(path)).append(",\"reason\":").append(
                    quote(file.declined())
                );
                if (file.diagnostic() != null) {
                    out.append(",\"line\":").append(file.diagnostic().line()).append(",\"column\":").append(
                        file.diagnostic().column()
                    );
                }
                out.append("}\n");
            }
            if (file.failure() != null) {
                out.append("{\"type\":\"failed\",\"file\":").append(quote(path)).append(",\"reason\":").append(
                    quote(file.failure())
                ).append(
                    "}\n"
                );
            }
            if (file.changed()) {
                out.append("{\"type\":\"repaired\",\"file\":").append(quote(path)).append(",\"rules\":").append(
                    array(List.copyOf(file.repairedBy()))
                ).append(
                    "}\n"
                );
            }
            for (Finding finding : file.findings()) {
                Explanations.Explanation explanation = Explanations.of(finding);

                out.append("{\"type\":\"finding\",\"file\":").append(quote(path))
                    .append(",\"line\":").append(finding.line())
                .append(",\"column\":").append(finding.column())
                .append(",\"rule\":").append(quote(finding.rule()))
                .append(",\"message\":").append(quote(finding.message()))
                .append(",\"repairable\":").append(finding.repairable())
                .append(",\"why\":").append(quote(explanation.rationale()))
                .append(",\"fix\":").append(quote(explanation.fix()))
                .append("}\n");
            }
        }
        out.append("{\"type\":\"summary\",\"mode\":").append(quote(result.mode().name().toLowerCase(Locale.ROOT)))
        .append(",\"files\":").append(result.files().size())
        .append(",\"maxLineLength\":").append(result.maxLineLength())
        .append(",\"repaired\":").append(result.changed())
        .append(",\"findings\":").append(result.findings())
        .append(",\"repairable\":").append(result.repairable())
        .append(",\"declined\":").append(result.declined())
        .append(",\"failed\":").append(result.failed())
        .append("}\n");

        return out.toString();
    }

    /**
     * A JSON array of strings.
     *
     * @param values the strings
     *
     * @return the array
     */
    private static String array(List<String> values) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            out.append(i == 0 ? "" : ",").append(quote(values.get(i)));
        }
        return out.append(']').toString();
    }

    /**
     * A JSON string literal.
     *
     * @param value the string
     */
    static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
