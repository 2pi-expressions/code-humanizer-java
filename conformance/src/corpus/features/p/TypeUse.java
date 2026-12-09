package p;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/** A type annotation for the fixtures that annotate types. */
@Target(ElementType.TYPE_USE)
@interface TypeUse {
}
