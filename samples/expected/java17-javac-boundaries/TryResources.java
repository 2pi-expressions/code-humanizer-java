// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

import java.io.IOException;
import java.io.StringReader;

class TryResources {
    @interface Marker {
    }

    int read(StringReader existing) throws IOException {
        try (
            existing;
            var inferred = new StringReader("a");
            StringReader typed = new StringReader("b");
            final var explicitlyFinal = new StringReader("c");
            final StringReader typedFinal = new StringReader("f");
            @Marker StringReader annotated = new StringReader("d");
            v\u0061r escaped = new StringReader("e");
        ) {
            return inferred.read() + typed.read() + explicitlyFinal.read()
            + annotated.read() + escaped.read() + typedFinal.read();
        }
    }
}
