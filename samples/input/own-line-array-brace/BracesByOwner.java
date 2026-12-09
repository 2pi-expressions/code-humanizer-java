import java.util.function.IntSupplier;
import java.io.Serializable;
class BracesByOwner implements IntSupplier,
    Serializable {
    int[] positions =
    {
        0, 1, 2
    };

    public int getAsInt()
    {
        if (positions.length > 0) {
            return positions[0];
        }
        // No initial position is specified.
        else {
            return -1;
        }
    }
}
