package com.twopiexpressions.humanizer.java.conformance.corpus;

import java.io.File;
import java.nio.file.Path;

/**
 * One source file of a corpus entry, with its content. The content is also on disk at {@link #path()}.
 *
 * @param entryId the corpus entry
 * @param rootName the name of the source root in output paths; empty for a Maven entry
 * @param root the source root directory
 * @param relativePath the file's path relative to the root
 * @param bytes the file's content
 * @param sourceLevel the Java source level to parse the file at
 * @param style the entry's layout style
 */
public record SourceUnit(
    String entryId,
    String rootName,
    Path root,
    Path relativePath,
    byte[] bytes,
    int sourceLevel,
    Style style
) {

    /**
     * The file on disk.
     */
    public Path path() {
        return root.resolve(relativePath);
    }

    /**
     * The file name, such as {@code Foo.java}.
     */
    public String fileName() {
        return relativePath.getFileName().toString();
    }

    /**
     * The path shown in reports: the root name, if any, and the relative path, with forward slashes.
     */
    public String displayPath() {
        String relative = relativePath.toString().replace(File.separatorChar, '/');
        return rootName.isEmpty() ? relative : rootName + "/" + relative;
    }

    /**
     * The same file with other content, stored under another root.
     *
     * @param newRoot the path
     * @param newBytes the file's bytes
     */
    public SourceUnit withContent(Path newRoot, byte[] newBytes) {
        return new SourceUnit(entryId, rootName, newRoot, relativePath, newBytes, sourceLevel, style);
    }
}
