// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes {@code results.jsonl}: one JSON object per file.
 */
public final class JsonLines {

    /**
     * Not instantiable: static members only.
     */
    private JsonLines() {
        // Static methods only.
    }

    /**
     * Writes the records of a run.
     *
     * @param result the result
     * @param file the file
     *
     * @throws IOException when a file cannot be read or written
     */
    public static void write(RunResult result, Path file) throws IOException {
        Files.createDirectories(file.getParent());

        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            for (FileRecord record : result.files()) {
                writer.write(toJson(record));
                writer.write('\n');
            }
        }
    }

    /**
     * One file's record as a JSON object.
     *
     * @param record the record
     */
    public static String toJson(FileRecord record) {
        Map<String, Object> checks = new LinkedHashMap<>();

        for (Map.Entry<String, CheckResult> entry : record.inputChecks().entrySet()) {
            CheckResult output = record.outputChecks().get(entry.getKey());
            checks.put(entry.getKey(), ordered("input", check(entry.getValue()), "output", check(output)));
        }
        return JsonWriter.write(
            ordered(
                "entry",
                    record.entryId(),
                "path",
                    record.path(),
                "inputParsed",
                    record.inputParsed(),
                "transform",
                    record.transformStatus(),
                "transformDetail",
                    record.transformDetail(),
                "changed",
                    record.changed(),
                "expectedFailure",
                    record.expectedFailure(),
                "failures",
                    record.failures().stream().map(
                        failure -> ordered("kind", failure.kind(), "detail", failure.detail())
                    ).toList(),
                "discrepancies",
                    record.discrepancies().stream().map(JsonLines::discrepancy).toList(),
                "checks",
                    checks,
                "repaired",
                    record.repaired()
            )
        );
    }

    /**
     * A discrepancy as JSON, with its triage.
     *
     * @param triaged the discrepancy
     *
     * @return the JSON object's fields
     */
    private static Map<String, Object> discrepancy(TriagedDiscrepancy triaged) {
        return ordered(
            "kind",       triaged.discrepancy().kind().name(),
            "rule",       triaged.discrepancy().rule(),
            "line",       triaged.discrepancy().line(),
            "lineText",   triaged.discrepancy().lineText(),
            "detail",     triaged.discrepancy().detail(),
            "verdict",    triaged.triage().map(entry -> entry.verdict().name()),
            "ledgerLine", triaged.triage().map(entry -> entry.lineNumber())
        );
    }

    /**
     * A checker's result as JSON.
     *
     * @param result the result
     *
     * @return the JSON object's fields
     */
    private static Map<String, Object> check(CheckResult result) {
        List<Map<String, Object>> findings = result.findings().stream().map(JsonLines::finding).toList();
        return ordered("status", result.status().name(), "problem", result.problem(), "findings", findings);
    }

    /**
     * A finding as JSON.
     *
     * @param finding the finding
     *
     * @return the JSON object's fields
     */
    private static Map<String, Object> finding(Finding finding) {
        return ordered(
            "rule",       finding.rule(),
            "line",       finding.line(),
            "column",     finding.column(),
            "repairable", finding.repairable(),
            "message",    finding.message()
        );
    }

    /**
     * An ordered map from alternating keys and values.
     *
     * @param keysAndValues the keys and values
     *
     * @return the map
     */
    private static Map<String, Object> ordered(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();

        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }
}
