// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reproduces the checked-in prose coefficients using the production feature extractor.
 */
final class ProseTraining {

    private static final List<String> CORPUS = List.of(
        "miscellaneous-non-natural.md", "query-examples.md", "script-examples.md", "simple-natural-language.md",
        "tricky-natural-language.md", "web-front-end.md"
    );

    private static final int PASSES = 2_000;
    private static final double STEP = 0.5;
    private static final double REGULARIZATION = 0.012;

    record Example(String location, String value, boolean prose, boolean holdout) {
    }

    record Result(int proseAccepted, int prosePreserved, int syntaxAccepted, int syntaxPreserved) {
    }

    private ProseTraining() {
    }

    public static void main(String[] args) throws IOException {
        List<Example> examples = read(Path.of(args[0]));
        double[] weights = fit(examples);
        StringBuilder body = new StringBuilder();
        body.append("package com.twopiexpressions.humanizer.java.engine.rules;\n\n");
        body.append("/**\n * Fitted from the labeled Markdown corpus by ProseTraining.\n */\n");

        body.append("final class ProseModel {\n\n    static final double THRESHOLD = ")
            .append(ProseModel.THRESHOLD).append(";\n\n    static final double[] COEFFICIENTS = {\n");

        for (Prose.Signal signal : Prose.Signal.values()) {
            body.append(String.format(Locale.ROOT, "        %.6f, // %s\n", weights[signal.ordinal()], signal));
        }
        body.append("    };\n\n    private ProseModel() {\n    }\n}\n");

        Path output = Path.of(args[1]);
        Files.createDirectories(output);
        Files.writeString(output.resolve("ProseModel.java"), body);
        System.out.println("Training: " + evaluate(examples, weights, false));
        System.out.println("Holdout:  " + evaluate(examples, weights, true));
        for (Example example : examples) {
            if (example.holdout() && example.prose() != Prose.accepted(Prose.evidence(example.value()), weights)) {
                System.out.printf("%s (%s)%n", example.location(), example.prose() ? "prose kept" : "syntax accepted");
            }
        }
    }

    static List<Example> read(Path folder) throws IOException {
        List<Example> examples = new ArrayList<>();
        for (String name : CORPUS) {
            List<String> lines = Files.readAllLines(folder.resolve(name));
            int sectionIndex = 0;
            for (int line = 0; line < lines.size(); line++) {
                String text = lines.get(line);
                if (text.startsWith("#")) {
                    sectionIndex = 0;
                }
                if (!text.startsWith("- ")) {
                    continue;
                }
                char quote = text.length() > 2 ? text.charAt(2) : 0;
                String location = name + ":" + (line + 1);
                if ((quote != '"' && quote != '`') || text.length() < 4 || text.charAt(text.length() - 1) != quote) {
                    throw new IllegalArgumentException("Invalid example at " + location);
                }
                String value = text.substring(3, text.length() - 1);
                boolean prose = quote == '"';
                if (prose) {
                    value = value.replace("\\\"", "\"");
                }
                examples.add(new Example(location, value, prose, ++sectionIndex % 5 == 0));
            }
        }
        return examples;
    }

    static double[] fit(List<Example> examples) {
        var training = examples.stream().filter(example -> !example.holdout()).toList();
        List<double[]> features = training.stream().map(e -> Prose.evidence(e.value()).signals()).toList();
        double[] weights = new double[Prose.Signal.values().length];
        for (int pass = 0; pass < PASSES; pass++) {
            double[] gradient = new double[weights.length];
            for (int i = 0; i < training.size(); i++) {
                double[] signals = features.get(i);
                double probability = 1 / (1 + StrictMath.exp(-Prose.score(signals, weights)));
                double error = probability - (training.get(i).prose() ? 1 : 0);
                for (int j = 0; j < gradient.length; j++) {
                    gradient[j] += error * signals[j];
                }
            }
            for (int i = 0; i < weights.length; i++) {
                double penalty = i == 0 ? 0 : REGULARIZATION * weights[i];
                weights[i] -= STEP * (gradient[i] / training.size() + penalty);
            }
        }
        return weights;
    }

    static Result evaluate(List<Example> examples, double[] weights, boolean holdout) {
        int proseAccepted = 0;
        int prosePreserved = 0;
        int syntaxAccepted = 0;
        int syntaxPreserved = 0;
        for (Example example : examples) {
            if (example.holdout() != holdout) {
                continue;
            }
            boolean accepted = Prose.accepted(Prose.evidence(example.value()), weights);
            if (example.prose()) {
                proseAccepted += accepted ? 1 : 0;
                prosePreserved += accepted ? 0 : 1;
            } else {
                syntaxAccepted += accepted ? 1 : 0;
                syntaxPreserved += accepted ? 0 : 1;
            }
        }
        return new Result(proseAccepted, prosePreserved, syntaxAccepted, syntaxPreserved);
    }
}
