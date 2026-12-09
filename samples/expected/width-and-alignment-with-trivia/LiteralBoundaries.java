// preserve this file note
class LiteralBoundaries {
    final long raw = 5L;
    
    final long escaped = (
        7\u006c
    );
    
    final String tabular = (
        "first	second"
    );
    
    final String printer = (
        "pagebreak"
    );
    
    final String editor = (
        "removeprevious"
    );
    
    final String delimiter = (
        "columnseparator"
    );
    
    final char tab = '	';
    
    LiteralBoundaries() { }
    void update() { }
    
    Runnable action = (
        () -> {}
    );
    
    void select(
        int selector
    ) {
        switch (
            selector
        ) {
            case 1:
                 // preserve the case note
            case 2:
                break;
            default:
                while (
                    selector--
                    > 0
                ) ;
        }
    }
}
