class QuotedTextBlock {
    String ordinary = "\u0041";
    String empty = "";
    String notice = \u0022\u0022\u0022
        One sentence long enough to cross the configured limit for the physical source file.
        \u0022\u0022\u0022;
    String mixed = "\u0022"
        This line is kept as part of a text block even with a mixture of quote spellings.
        \u0022"\u0022;
}
