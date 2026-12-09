class QuotedRows {
    String aligned = (
        "first row\r\n" +
        "second row"
    );
    
    String ordinary(
        String prefix
    ) {
        return (
            prefix
            + "first row"
        );
    }
    
    int sum = (
        1
        + 2
    );
    
    boolean gate = (
        false
        && true
    );
    
    String tail(
        String suffix
    ) {
        return (
            "begin"
            + suffix
        );
    }
    
    String operatorByItself = (
        "first"
        + "second"
    );
    
    String gap = (
        "first"
        
        + "second"
    );
    
    String uneven = (
        "first"
        + "second"
    );
    
    String commentAtBreak = (
        "first" /* preserve the comment
        at this boundary */ + "second"
    );
    
    String escapedQuotes = (
        \u0022first\u0022
        + "second"
    );
    
    String textBlock = (
        """
        first
        """
        + "second"
    );
}
