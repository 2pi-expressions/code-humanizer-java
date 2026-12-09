import java.time.Duration;
import module java.base;
import static java.util.Objects.requireNonNull;

/**
 * Uses both a module import and targeted imports.
 */
class ModernImports {
    Duration pause(List<String> names) {
        return Duration.ofSeconds(requireNonNull(names).size());
    }
}
