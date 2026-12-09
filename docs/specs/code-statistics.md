# Code statistics design

`FileStatistics` measures the physical width of every nonblank line with the configured tab width.
It also records whether the line is code, the line's lower bound under the break analysis, and any fixed exemption.
Statistics and the checker share the package, import, and text-block classifications and the comment-floor calculation.
Statistics use the same formatter-disabled ranges as the engine.

- Physical widths include comments, text-block content, package and import declarations, and disabled regions.
- The enforced distribution uses the effective line limit and excludes fixed exemptions. A comment whose indivisible
  content exceeds that limit is exempt there as well.
- The shortest feasible limit is estimated from the largest floor among non-exempt code lines.
- The automatic recommendation uses non-exempt code widths and breakable-comment floors. A width over 80 is discarded
  if it lies above the third quartile plus three interquartile ranges for the project or for a file with at least
  20 eligible lines. The limit is the first of 80, 120, 132, and 160 that fits the nearest-rank 99.9th percentile,
  or that percentile rounded up to a multiple of ten. The recommendation falls back to 120 with no eligible widths.

Both front ends use the shared runner to analyze the selected sources, report the number declined, and resolve
`auto`. They render plain text by default and use the same measurements when Markdown is requested.
[Usage and options](../usage.md#cli)
