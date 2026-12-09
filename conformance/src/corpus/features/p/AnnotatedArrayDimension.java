package p;

/** A type annotation on a later dimension of an array creation. */
class AnnotatedArrayDimension {
    Object grid = new int[3] @TypeUse [];
}
