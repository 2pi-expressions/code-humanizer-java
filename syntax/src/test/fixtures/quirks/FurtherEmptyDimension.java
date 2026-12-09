/** An array creation with a further empty dimension: the element type's span holds the dimensions. */
class FurtherEmptyDimension {
    Object[][] grid = new Object[3][];
    Object annotated = new int[3] @A [];
}
