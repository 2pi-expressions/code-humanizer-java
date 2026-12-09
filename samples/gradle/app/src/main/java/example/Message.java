package example;

public record Message(String text) {

    public boolean isBlank() {
        return text.isBlank();
    }
}
