package samples.declarations;

import java.util.Map;
import static java.util.Objects.requireNonNull;

import java.util.List;
import static java.util.Collections.emptyList;
import java.util.*;

/** Imports in Google's order; the star import is reported. */
class Imports {
    List<String> names = emptyList();
    Map<String, String> map = requireNonNull(null);
}
