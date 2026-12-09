# How Java Humanizer helps people read code

The first time you read a Java method, you can learn a surprising amount by following its left edge. It leads
from the method into its work, then steps in again for the details of a branch, a switch arm, or a call. Later,
when you come back to change the method, that same outline lets you find the part you care about. Java gives us
braces, parentheses, and operators to build the outline with. Humanizer uses them to make code approachable for
the people who read it, whether it came from a colleague or a generator.

## Finding your place

A source file begins by giving the reader some context. The package says where the type lives, and the imports
tell you which names it draws from elsewhere. An orderly import list makes a name easy to find, and sometimes
a comment explains a grouping the author had in mind. A blank line after the imports gives the reader a pause
before the type and its opening documentation. The same rhythm carries through the type. Overloads are easiest
to compare when they are near one another. Annotations travel with the declaration they describe, and a Javadoc
comment begins a new group with the member that follows it. A brace already provides that separation for the
first documented member in a block. Later members, including enum constants, need the space above the comment.
[Documented members and enum entries](../samples/expected/declared-members-with-block-comments/Records.java)

Inside a method, a line for each statement helps the reader follow what happens next. When several statements
belong to one small task, keeping them together makes the task apparent. A multiline declaration or expression
has a shape of its own, so it can benefit from the same space that sets off a paragraph. Giving each variable
its own declaration makes it easier to see where its value comes from, especially when the values will change
independently. Array brackets next to the type help the reader take in the whole type on that first pass.

## Following a thought across lines

A body can begin at the end of its header or below it. Either layout can make the relationship clear. Once a
group spans several lines, an indentation step takes the reader into its contents and a closing marker brings
them back. Markers that opened together can close together, while a brace after a long list of inherited types
can mark the point where the header finally gives way to the body. Keeping `else` or `catch` beside the preceding
closing brace makes the next part of the statement easy to recognize.

A long expression still needs to read as a single thought. Start where the main terms meet, then look inside
the terms for more room. A continuation operator or a method-chain dot at the start of the next line lets the
reader see immediately how it connects. If a short separator literal and the following term both fit, they can
travel together. A wrapped statement can read well at one left margin, and projects that set continuations
inward can use a single, consistent step. Parentheses can frame a multiline return value or assignment, and
braces can make a wrapped single-statement body easier to follow. In a multiline list, a line for each entry
makes its boundaries clear and makes the next addition easy to review. A trailing comma can help keep that
addition local where Java and the project's settings allow one. A compact row of short related values can
still be the clearest way to show their pattern. [Expression wrapping](../samples/expected/width-of-literal-and-generic-spans/LiteralHead.java)

The right width depends on where the code will be read. A project can choose it or have Humanizer estimate it
from the source. When a trailing comment is what runs past the margin, the best place for it may be above the
code it describes. A string presents a different kind of line. Its words may be destined for a help message,
a report, or a log. With string reflow enabled, Humanizer can give an overlong constant more room on the source
page while keeping the exact text that reaches that reader. Embedded newlines give it the first places to break,
and matching quotation columns help the author follow the text down the page. Sometimes the same page holds
a query or script whose indents already help a reader see how it works. Automatic reflow looks for ordinary
prose and gives those structured strings room to keep their original shape.

## Reading down a column

Sometimes a reader wants to compare values vertically. Whole numbers share a right edge so the units digits
line up. Decimal numbers share the decimal point, with signs and type suffixes kept visible. An uppercase
`L` on a long integer helps the reader distinguish the suffix from the digits. In a map, the keys
guide the eye and the values can begin after the widest key. When that leaves too little room, a simple gap can
keep each pair together, or the value can move one step inward beneath its key. Each layout keeps the lookup
clear. A useful table also depends on knowing which things are pairs, and the author may recognize relationships
that the syntax leaves implicit. [Numeric alignment](../samples/expected/list-alignment-width/PackedNumbers.java) · [Map layout](../samples/expected/pair-indentation-and-width/NumberedEntries.java)

That is why Humanizer gives an existing readable arrangement room to stay. A few extra spaces may show a
connection that mattered to the author. Ordinary spaces help the eye pick out an operator or a separator,
while a call's opening parenthesis stays close to its name. A comment belongs with the code it explains, and
Javadoc margins can be tidied while preserving prose and preformatted material. When people are editing the
same area on different branches, a repair confined to changed lines keeps routine style fixes from becoming
merge conflicts. If repairs cycle through the original source, the file stays as it was and a diagnostic
explains what happened.

An explicit format run also standardizes optional operator spacing, so it deserves a look when the code uses
such spacing to align a group. When a safe repair depends on knowing what the author meant, a finding leaves
the decision with the person who can make it.

The style ideas carry over to other languages. Java's formatting contract gives the precise checks and settings
for this implementation. Common style guide ·
[Java formatting contract](formatting-contract.md)
