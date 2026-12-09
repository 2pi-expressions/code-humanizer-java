/** An existing variable as a resource: its span includes the ';' after it. */
class ResourceVariable {
    void m(java.io.Reader in, java.io.Writer out) throws java.io.IOException {
        try (in; out) {
            out.write(in.read());
        }
    }
}
