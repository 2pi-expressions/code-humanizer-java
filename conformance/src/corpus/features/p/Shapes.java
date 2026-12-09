package p;

/** Sealed types, records, and pattern matching. */
public sealed interface Shapes permits Shapes.Circle, Shapes.Square, Shapes.Group {

    record Circle(double radius) implements Shapes {
    }

    record Square(double side) implements Shapes {
        public Square {
            if (side < 0) {
                throw new IllegalArgumentException("negative side");
            }
        }
    }

    record Group(Shapes first, Shapes second) implements Shapes {
    }

    static double area(Shapes shape) {
        return switch (shape) {
            case Circle c -> Math.PI * c.radius() * c.radius();
            case Square(double side) when side == 0 -> 0;
            case Square(var side) -> side * side;
            case Group(Circle _, var second) -> area(second);
            case Group(var first, var second) -> area(first) + area(second);
        };
    }

    static String describe(Object value) {
        if (value instanceof Circle(double radius) && radius > 1) {
            return "large circle";
        }
        if (value instanceof String text && !text.isEmpty()) {
            return text;
        }
        return switch (value) {
            case null -> "null";
            case Integer i when i > 0 -> "positive";
            case Integer _ -> "integer";
            default -> {
                String name = value.getClass().getSimpleName();
                yield name.toLowerCase();
            }
        };
    }
}
