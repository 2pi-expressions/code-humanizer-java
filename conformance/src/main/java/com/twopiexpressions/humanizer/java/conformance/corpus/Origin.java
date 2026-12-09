package com.twopiexpressions.humanizer.java.conformance.corpus;

import java.util.List;

/**
 * Where a corpus entry's sources come from.
 */
public sealed interface Origin {

    /**
     * The sources jar of Maven coordinates, unpacked by the Gradle corpus tasks.
     *
     * @param coordinates {@code group:artifact:version}
     */
    record Maven(String coordinates) implements Origin {
    }

    /**
     * Source directories of this repository.
     *
     * @param directories paths relative to the repository root
     */
    record Local(List<String> directories) implements Origin {

        /**
         * Copies the list.
         */
        public Local {
            directories = List.copyOf(directories);
        }
    }
}
