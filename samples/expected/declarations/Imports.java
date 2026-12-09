package samples.declarations;

import static java.util.Collections.emptyList;
import static java.util.Objects.requireNonNull;

import java.util.*;
import java.util.List;
import java.util.Map;

/**
 * Imports in Google's order; the star import is reported.
 */
class Imports {
    List<String> names = emptyList();
    Map<String, String> map = requireNonNull(null);
}
