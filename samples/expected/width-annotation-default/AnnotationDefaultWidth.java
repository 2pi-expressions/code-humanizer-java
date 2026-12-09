@interface Label { String value(); }

@interface Nested { Label value(); }

@interface AnnotationDefaultWidth {
    Nested option() default @Nested(
        @Label(
            "Retain this label when the widths of the surrounding arguments change."
        )
    ); }
