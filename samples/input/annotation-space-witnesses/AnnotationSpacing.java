class AnnotationSpacing {
    @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
    @interface Component {}

    String @AnnotationSpacing.Component [] qualified;
    String @AnnotationSpacing.Component [] column(int i) {
        java.util.function.ToIntFunction<String> width = String :: length;
        return new String @AnnotationSpacing.Component [width.applyAsInt("item")];
    }

    void print(String @AnnotationSpacing.Component ... values) {}
}
