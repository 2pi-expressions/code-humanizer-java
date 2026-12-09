package fixture.archives;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

@Target(ElementType.PACKAGE)
@interface ArchivePackage {
    String[] value();
}
