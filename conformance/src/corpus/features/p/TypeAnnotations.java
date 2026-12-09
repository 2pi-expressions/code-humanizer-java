package p;

import java.io.IOException;
import java.util.List;

/** Type annotations on array dimensions, a qualified type, a wildcard and its bound, and a thrown type. */
class TypeAnnotations {
    int @TypeUse [] @TypeUse [] grid;
    java.lang.@TypeUse String qualified;
    List<@TypeUse ? extends @TypeUse Number> wildcard;

    void thrower() throws @TypeUse IOException {
    }
}
