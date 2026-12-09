import java.util.Map;

class DecimalKeyWidths {
    static Object belowLimit(
        int west, int east
    ) {
        return Map.of(
            0x1ffffffffffffffL, west,
            0.123456789012345,  east
        );
    }
    
    static Object movedKey(
        int west, int east
    ) {
        return Map.of(
            1000.0, west,
            /* applies to the low end */
               1.1, east
        );
    }
    
    static Object obstructedSeparators(
        Runnable finish
    ) {
        return Map.of(
            "input" /* belongs to the key */
            , finish,
            "output",
                
                /* belongs to the value */
                finish
        );
    }
    
    Object callForms(String a, String b) {
        Object explicit = Context.merge(
            "long name", a,
            "short",     b
        );
        Object receiverCall = (
            context().merge(
                "long name",
                "alpha",
                "short",
                "beta"
            )
        );
        return receiverCall;
    }
    
    static Context context() {
        return new Context();
    }
    
    static class Context {
        static Object merge(
            Object... entries
        ) {
            return entries;
        }
    }
}
