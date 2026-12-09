class Annotated {
    @Deprecated
    @Example(
        value = "argument that makes these annotations too wide"
    )
    void run() {
        execute(() -> {
            // why the opening line has to move its comment
            work();
        }); // why the closing comment moves above its opener
    }
}
