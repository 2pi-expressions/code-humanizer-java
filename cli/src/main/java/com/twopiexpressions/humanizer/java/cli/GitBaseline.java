// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only snapshot of the selected Git baseline. Git owns worktree and index interpretation.
 */
final class GitBaseline {

    private final Path root;
    private final Set<Path> paths = new HashSet<>();
    private final Map<Path, String> blobs = new HashMap<>();
    private final Set<Path> conflicts = new HashSet<>();

    GitBaseline(Path root, String mode) throws IOException {
        this.root = root;
        for (String path : records(require("ls-files", "-z", "--cached", "--others", "--exclude-standard"))) {
            paths.add(root.resolve(path));
        }
        if (mode.equals("index")) {
            for (String record : records(require("ls-files", "--stage", "-z"))) {
                int tab = record.indexOf('\t');
                String[] fields = record.substring(0, tab).split(" ");
                Path path = root.resolve(record.substring(tab + 1));
                if (!fields[2].equals("0")) {
                    conflicts.add(path);
                } else if (fields[0].startsWith("100")) {
                    blobs.put(path, fields[1]);
                }
            }
        } else {
            Result head = execute("rev-parse", "--verify", "--quiet", "HEAD");
            if (head.status() == 0) {
                String object = new String(head.bytes(), StandardCharsets.US_ASCII).strip();
                for (String record : records(require("ls-tree", "-r", "-z", object))) {
                    int tab = record.indexOf('\t');
                    String[] fields = record.substring(0, tab).split(" ");
                    if (fields[0].startsWith("100")) {
                        blobs.put(root.resolve(record.substring(tab + 1)), fields[2]);
                    }
                }
            } else if (head.status() != 1) {
                throw new IOException("Cannot resolve Git HEAD in " + root);
            }
        }
    }

    static Path root(Path directory) {
        for (Path parent = directory.toAbsolutePath().normalize(); parent != null; parent = parent.getParent()) {
            if (Files.exists(parent.resolve(".git"))) {
                return parent;
            }
        }
        throw new IllegalArgumentException("Git changed-line selection requires a worktree: " + directory);
    }

    Set<Path> paths() {
        Set<Path> candidates = new HashSet<>(paths);
        candidates.addAll(blobs.keySet());
        return Set.copyOf(candidates);
    }

    boolean contains(Path path) {
        return paths.contains(path) || blobs.containsKey(path);
    }

    /**
     * Avoids launching Git for unchanged files. SHA-256 repositories use the same blob header.
     *
     * @param path the working file
     * @param bytes the working file's current content
     *
     * @return whether the content hashes to the baseline blob recorded for the file
     */
    boolean identical(Path path, byte[] bytes) {
        String blob = blobs.get(path);
        if (blob == null) {
            return false;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(blob.length() == 64 ? "SHA-256" : "SHA-1");
            digest.update(("blob " + bytes.length + "\0").getBytes(StandardCharsets.US_ASCII));
            return blob.equals(HexFormat.of().formatHex(digest.digest(bytes)));
        } catch (NoSuchAlgorithmException e) {
            // Defensive path (expected): Ordinary JVMs provide Git’s hash algorithms. A restricted provider set may
            // omit one. PackagedCliTest.stopsWhenTheRuntimeProvidesNoGitObjectHashAndLeavesTheWorktreeAlone removes
            // the SHA-1 providers of a separate JVM to reach this.
            throw new IllegalStateException(e);
        }
    }

    byte[] before(Path path) throws IOException {
        if (conflicts.contains(path)) {
            throw new IOException("The Git index has unresolved entries for " + path);
        }
        String blob = blobs.get(path);
        return blob == null ? new byte[0] : require("cat-file", "blob", blob);
    }

    private static List<String> records(byte[] bytes) {
        String output = new String(bytes, StandardCharsets.UTF_8);
        return output.isEmpty() ? List.of() : List.of(output.split("\u0000"));
    }

    /**
     * A finished Git command.
     *
     * @param status the command's exit status
     * @param bytes its standard output
     */
    record Result(int status, byte[] bytes) {
    }

    private byte[] require(String... arguments) throws IOException {
        Result result = execute(arguments);
        if (result.status() != 0) {
            throw new IOException("Git " + arguments[0] + " failed in " + root + " (exit " + result.status() + ")");
        }
        return result.bytes();
    }

    private Result execute(String... arguments) throws IOException {
        List<String> command = new ArrayList<>(List.of("git", "-C", root.toString()));
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().put("GIT_OPTIONAL_LOCKS", "0");
        builder.environment().put("GIT_NO_REPLACE_OBJECTS", "1");
        builder.environment().put("GIT_NO_LAZY_FETCH", "1");
        builder.environment().put("GIT_ALLOW_PROTOCOL", "");
        return collect(builder.start(), root);
    }

    /**
     * Reads a started command's output, waits for its exit status, and then stops the process. An interrupt while
     * waiting, such as a cancelled Gradle worker, stops the process and stays set for the caller.
     *
     * @param process the started process; its standard input is closed at once
     * @param root the worktree the command reads, which the diagnostic names
     *
     * @return the exit status and the standard output
     *
     * @throws IOException when the output cannot be read, or the wait is interrupted
     */
    static Result collect(Process process, Path root) throws IOException {
        try (var output = process.getInputStream()) {
            process.getOutputStream().close();
            byte[] bytes = output.readAllBytes();
            return new Result(process.waitFor(), bytes);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while reading Git metadata in " + root, e);
        } finally {
            process.destroy();
        }
    }
}
