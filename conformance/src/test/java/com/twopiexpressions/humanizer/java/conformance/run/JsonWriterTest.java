// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JsonWriterTest {

    @Test
    void writesEmptyGroupsAndMixedEvidenceValuesOnOneLine() {
        URI source = URI.create("file:///corpus/Java%20Sample.java");
        List<?> entries = List.of(Map.of(), List.of(), Optional.empty(), Optional.of(2), source);

        assertThat(JsonWriter.write(entries)).isEqualTo("[{},[],null,2,\"file:///corpus/Java%20Sample.java\"]");
    }
}
