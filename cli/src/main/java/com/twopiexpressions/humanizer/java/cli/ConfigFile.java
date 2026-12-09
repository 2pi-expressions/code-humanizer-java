// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Settings;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Reads the settings of a project from its settings file, so that a team writes them once and every front end, the
 * command line, the Gradle plugin, and editors to come, applies the same ones. The names are those of the formatting
 * contract, as {@link com.twopiexpressions.humanizer.java.engine.Settings} accepts them.
 *
 * <p>Use {@code config/humanizer.yml} under the project directory. Names at the project's root, such as
 * {@code .humanizer.yml}, are found too.
 *
 * <p>Two forms are read, chosen by the file's extension:
 * <ul>
 *   <li>{@code .properties}: Java properties, such as {@code max-line-length=120};</li>
 *   <li>{@code .yaml} or {@code .yml}: flat YAML, one {@code name: value} per line, with {@code #} comments and
 *   optional quotes around the value. Nested YAML is not read: the settings have no structure, and a full YAML parser
 *   would be a dependency for nothing.</li>
 * </ul>
 */
public final class ConfigFile {

    /**
     * The file names a front end looks for when it is not told which file to read, in the order it tries them.
     */
    public static final String DEFAULT_PATH = "config/humanizer.yml";

    private static final List<String> DEFAULT_NAMES = List.of(
        DEFAULT_PATH,
        "config/humanizer.yaml",
        "config/humanizer.properties",
        ".humanizer.yml",
        ".humanizer.yaml",
        ".humanizer.properties",
        "humanizer.properties",
        "humanizer.yaml",
        (
            "humanizer.yml"
        )
    );

    /**
     * Not instantiable: static members only.
     */
    private ConfigFile() {
        // Static members only.
    }

    /**
     * Reads the settings of a file.
     *
     * @param file
     *     a {@code .properties}, {@code .yaml}, or {@code .yml} file
     *
     * @return
     *     the settings by name, in the order the file gives them
     *
     * @throws IOException
     *     when the file cannot be read
     *
     * @throws IllegalArgumentException
     *     when the extension is none of the three, or a YAML line is not {@code name: value}
     */
    public static Map<String, String> read(Path file) throws IOException {
        String name = file.getFileName().toString();
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (name.endsWith(".properties")) {
            Properties properties = new Properties();
            properties.load(new StringReader(text));
            Map<String, String> settings = new LinkedHashMap<>();
            for (String key : properties.stringPropertyNames()) {
                settings.put(key, properties.getProperty(key));
            }
            return settings;
        }
        if (name.endsWith(".yaml") || name.endsWith(".yml")) {
            return yaml(file, text);
        }
        throw new IllegalArgumentException("A settings file ends with .properties, .yaml, or .yml: " + file);
    }

    /**
     * The first default settings file in a directory, if any.
     *
     * @param directory where to look
     *
     * @return the file, or {@code null} when no settings file exists there
     */
    public static Path find(Path directory) {
        for (String name : DEFAULT_NAMES) {
            Path file = directory.resolve(name);
            if (Files.isRegularFile(file)) {
                return file;
            }
        }
        return null;
    }

    /**
     * The nearest settings file: in a directory, or else in its nearest parent that has one, up to and including the
     * root of the repository, the first directory that holds {@code .git}, or the root of the file system.
     *
     * @param directory where to start looking
     *
     * @return the file, or {@code null} when there is none
     */
    public static Path findUp(Path directory) {
        for (Path current = directory.toAbsolutePath().normalize(); current != null; current = current.getParent()) {
            Path found = find(current);
            if (found != null) {
                return found;
            }
            if (Files.exists(current.resolve(".git"))) {
                return null;
            }
        }
        return null;
    }

    /**
     * Creates a settings template if absent, leaving any existing regular file byte-identical.
     *
     * @param file
     *     the {@code .yml} or {@code .yaml} file to create
     *
     * @return
     *     whether the template was written; {@code false} when a regular file already exists there
     *
     * @throws IOException
     *     when the file or its directory cannot be created, or the path exists but is not a regular file
     */
    public static boolean initialize(Path file) throws IOException {
        if (!file.getFileName().toString().matches(".*\\.ya?ml")) {
            throw new IllegalArgumentException("The settings template must end in .yml or .yaml");
        }
        Files.createDirectories(file.toAbsolutePath().getParent());
        try {
            Files.writeString(file, template(), StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE_NEW);
            return true;
        } catch (java.nio.file.FileAlreadyExistsException exists) {
            if (!Files.isRegularFile(file)) {
                throw exists;
            }
            return false;
        }
    }

    /**
     * The text of a new settings file: every setting, commented out with its default, and the values it takes, so that
     * a team uncomments what it changes and the defaults stay in force for the rest.
     *
     * @return the YAML text
     */
    public static String template() {
        Map<String, String> defaults = Settings.values(Configuration.defaults());
        StringBuilder out = new StringBuilder();

        out.append("# 2pi Code Humanizer settings, read by the 2pih4j command, the Gradle plugin, and editors.\n")
            .append("# The names are those of the formatting contract. Each setting shows its default;\n")
        .append("# uncomment a line to change it. '2pih4j settings' lists them too.\n\n")
        .append("# source-level: 25    # omit to infer from the build or running JDK\n")
        .append("# encoding: UTF-8\n")
        .append("# rules: \"\"          # comma-separated rule IDs, empty means all\n")
        .append("# skip-rules: \"\"     # comma-separated rule IDs\n\n")
        .append("# changed: all\n")
        .append("# before-tree: path/to/baseline\n")
        .append("# spillover: strict\n")
        .append("# full-on: both\n")
        .append("# full-change-percent: 75\n")
        .append("# full-unchanged-max: 10\n")
        .append("# full-unchanged-percentile: 75\n")
        .append("# full-unchanged-percentile-max: 3\n")
        .append("# full-trigger: or\n\n");

        Settings.names().forEach((name, values) -> {
            String line = "# " + name + ": " + defaults.get(name);
            out.append(line).append(" ".repeat(Math.max(1, 52 - line.length()))).append("# ").append(values).append(
                '\n'
            );
        });
        return out.toString();
    }

    /**
     * Reads flat YAML: one {@code name: value} per line, with comments and optional quotes.
     *
     * @param file the file, for error messages
     * @param text its text
     *
     * @return the settings, in the file's order
     */
    private static Map<String, String> yaml(Path file, String text) {
        Map<String, String> settings = new LinkedHashMap<>();
        String[] lines = text.split("\r\n|\r|\n");
        for (int i = 0; i < lines.length; i++) {
            String line = stripComment(lines[i]).strip();
            if (line.isEmpty() || line.equals("---")) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                throw new IllegalArgumentException(
                    file + ":" + (i + 1) + ": expected 'name: value', found '" + lines[i].strip() + "'"
                );
            }
            String value = line.substring(colon + 1).strip();
            if (
                value.length() >= 2 && (
                    value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'")
                )
            ) {
                value = value.substring(1, value.length() - 1);
            }
            settings.put(line.substring(0, colon).strip(), value);
        }
        return settings;
    }

    /**
     * The line without a {@code #} comment, which begins at a {@code #} outside quotes.
     *
     * @param line the line
     */
    private static String stripComment(String line) {
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                quote = c == quote ? 0 : quote;
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '#') {
                return line.substring(0, i);
            }
        }
        return line;
    }
}
