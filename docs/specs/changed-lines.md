# Changed-line repair and formatting

Whole-file work remains the default. A partial invocation supplies inclusive line ranges in the working file
or derives them from a pair of files, matching paths in two trees, HEAD, or the Git index.
[Usage and defaults](../usage.md#repair-or-format-changed-lines)

HEAD is the convenient baseline for a collaborative workflow because it covers the full working-tree change
since the commit. The index is useful after staging. Both use Git's local plumbing to snapshot baseline blobs
and read literal path records. Git handles the index, ignore rules, object format and linked worktrees. A Java
Git library would add a second implementation and a dependency. Unified patch parsing would introduce hunk
and path quoting behavior and produce different comparisons for Git and filesystem baselines.

The Java comparison finds a longest common subsequence of physical line contents using linear working storage.
It trims common prefixes and suffixes. Its worst-case time is quadratic in the remaining spans. Identical Git
blobs skip content comparison and unchanged files skip parsing. A staged conflict has no single index baseline
and produces an error.

The parser reads each working file as a whole. Rule repairs are atomic. Original line ownership follows
untouched text and is inherited by inserted text. Removing a line break that would merge an outside line
requires that line too. The scope check uses a conservative footprint for multi-line replacements.

Strict mode rejects repairs with outside lines in the footprint. Minimal spillover runs eligible zero-expansion
repairs first. Each expansion chooses a related repair with the fewest additional original lines among the
candidates available at that pass. The normal rule and finding order breaks ties. Both modes respect formatter-off
regions and report related unresolved findings. Only files with selected lines can promote to whole-file work.

Explicit `format` adds horizontal normalization around operators to the standard repair rules. Both commands
use the same scope, reparse, and reporting machinery.
