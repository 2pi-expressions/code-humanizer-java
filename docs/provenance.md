# How Code Humanizer for Java came to be

I've worked on the problem of readable source for years, both personally and at
work. Sometimes the trouble was too little agreement about layout. Sometimes a
mechanical style went so far that it erased choices people had made to help one
another read the code. We also had to live with the source control side of it.
A consistent style can avoid unnecessary changes, and reformatting unrelated
lines can get in the way of reviewing or merging a real change.

Media publishing gave me a way to think about the balance. A house style helps
orient a reader, and editors and designers still make decisions about the
material in front of them. I'd applied that idea to code before, including in
an earlier tool of my own called Humane Java. I never had the time to finish
it, but I still felt the problem was worth working on. Code Humanizer for Java
gave me a chance to take those ideas further. The familiar concerns about
diffs and merges still matter to me. I wanted to make the reader's experience
the deciding consideration.
[Why a Java Code Humanizer](why.md)

## What went into building it

A lot of this work will look familiar to anyone who has used a formatter. The
choices about which edits to make and which layouts to preserve are the part I
wanted to share. That matters more as developers have more generated code to
read and review. AI made it practical for me to rework the tool and its
guidance well enough for other people to use in the time I had, which made
opening the work worth doing. I made a deliberate choice to spend substantial
time combating slop and other quality problems so people could use a repair
tool on their own files with confidence. A repair has to preserve the program
and deliberate layout that already satisfies the rules. Before-and-after
fixtures pin down specific results. The evaluation harness also checks real
Java in different styles and deliberately damaged layouts. It checks that
repaired source parses to an equivalent compiler tree, that comments and file
properties survive, and that a second run makes no further edits.

Keeping the evidence useful took work of its own. The coverage guide
distinguishes tests with specific assertions from broader runs that exercise
the code under selected checks. The gap ledger records what still needs a test
or a separate kind of evidence. I checked the design and significant changes
closely, and my own line-by-line review covered part of the implementation.
[How the test harness checks repairs](harness-guide.md)

I also wanted the work to be easy to try and explain. The usage guide covers
previewing and applying repairs, the samples show expected results, and the
rules explain what the tool will change. Gradle can set up the agent skill with
the same guidance. The CLI and Gradle plugin have documented ways to install
them, and the release workflow is set up to stage versioned artifacts for
review.
[Usage guide](usage.md) · [Build and release](contributors/releasing.md)

## Who I hope will find it useful

You can get a feel for the tool by running it on Java you already know and
looking at what it proposes to change. That works just as well on a handwritten
patch as on one from an agent. If you're still figuring out where AI might
help, the rule finding gives you something concrete to compare with what the
agent did. If you already use agents in a team, you can run the same checks in
Gradle and review the result alongside your usual tests.

## A shared home for the work

I use the tool on my own Java code, and I’m likely to make changes when I find
something that needs attention.

I’d be grateful for feedback and contributions. The 2π Expressions profile
explains why I wanted a common home for this work.
[About 2π Expressions](https://github.com/2pi-expressions)
