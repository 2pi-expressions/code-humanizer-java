package p;

/** A type annotation on the first dimension of an array creation. */
class AnnotatedArrayCreation {
    Object sized = new int @TypeUse [3];
    Object initialized = new String @TypeUse [] {};
}
