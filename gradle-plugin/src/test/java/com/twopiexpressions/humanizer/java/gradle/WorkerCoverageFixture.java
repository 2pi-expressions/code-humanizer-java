// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.regex.Pattern;
import org.jacoco.core.instr.Instrumenter;
import org.jacoco.core.runtime.OfflineInstrumentationAccessGenerator;

/**
 * Builds a test-only plugin JAR that records coverage from Gradle's isolated worker JVM.
 */
final class WorkerCoverageFixture {

    static final String WORKER = HumanizerWork.class.getName().replace('.', '/');
    private static final String PRODUCTION_PACKAGE = "com/twopiexpressions/humanizer/java/";

    private WorkerCoverageFixture() {
    }

    static String instrument(Path project, String classpath, Path recording, Path runtime) throws IOException {
        String[] entries = classpath.split(Pattern.quote(File.pathSeparator));
        String workerClass = WORKER + ".class";
        int classes = 0;
        while (classes < entries.length && !Files.isRegularFile(Path.of(entries[classes]).resolve(workerClass))) {
            classes++;
        }
        if (classes == entries.length) {
            throw new IOException("Plugin test classpath does not contain " + workerClass);
        }
        Path originals = Path.of(entries[classes]);
        Path fixture = project.resolve("worker-coverage.jar");
        Instrumenter instrumenter = new Instrumenter(new OfflineInstrumentationAccessGenerator());
        try (
            JarOutputStream jar = new JarOutputStream(Files.newOutputStream(fixture));
            var files = Files.walk(originals);
            JarFile agent = new JarFile(runtime.toFile())
        ) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = originals.relativize(file).toString().replace('\\', '/');
                byte[] bytes = Files.readAllBytes(file);
                write(jar, name, instrumenter, bytes);
            }
            // Gradle passes the worker's code source through isolation. Place its runtime in that same JAR.
            for (JarEntry entry : agent.stream().filter(item -> item.getName().endsWith(".class")).toList()) {
                try (var source = agent.getInputStream(entry)) {
                    write(jar, entry.getName(), source.readAllBytes());
                }
            }
            Properties options = new Properties();
            options.setProperty("destfile", recording.toString());
            ByteArrayOutputStream configuration = new ByteArrayOutputStream();
            options.store(configuration, "Worker fixture coverage");
            write(jar, "jacoco-agent.properties", configuration.toByteArray());
        }
        entries[classes] = fixture.toString();
        for (int index = 0; index < entries.length; index++) {
            Path entry = Path.of(entries[index]);
            if (index != classes && Files.isRegularFile(entry) && entry.getFileName().toString().endsWith(".jar")) {
                entries[index] = instrumentArchive(project, instrumenter, entry).toString();
            }
        }
        return String.join(File.pathSeparator, entries);
    }

    private static Path instrumentArchive(Path project, Instrumenter instrumenter, Path input) throws IOException {
        try (JarFile archive = new JarFile(input.toFile())) {
            if (archive.stream().noneMatch(entry -> productionClass(entry.getName()))) {
                return input;
            }
            Path fixture = project.resolve("coverage-" + input.getFileName());
            try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(fixture))) {
                for (JarEntry entry : archive.stream().filter(item -> !item.isDirectory()).toList()) {
                    try (var source = archive.getInputStream(entry)) {
                        write(jar, entry.getName(), instrumenter, source.readAllBytes());
                    }
                }
            }
            return fixture;
        }
    }

    private static boolean productionClass(String name) {
        return name.startsWith(PRODUCTION_PACKAGE) && name.endsWith(".class");
    }

    private static void write(
        JarOutputStream jar, String name, Instrumenter instrumenter, byte[] bytes
    ) throws IOException {
        write(jar, name, productionClass(name) ? instrumenter.instrument(bytes, name) : bytes);
    }

    private static void write(JarOutputStream jar, String name, byte[] bytes) throws IOException {
        jar.putNextEntry(new JarEntry(name));
        jar.write(bytes);
        jar.closeEntry();
    }
}
