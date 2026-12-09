import java.io.ByteArrayInputStream;
import java.io.IOException;

class LongResources {
    int load(
        byte[] requestBuffer, byte[] responseBuffer
    ) throws IOException {
        try (
            var request = new ByteArrayInputStream(
                requestBuffer
            );
            var response = new ByteArrayInputStream(
                responseBuffer
            )
        ) { return request.read() + response.read(); }
    }

    String format(
        int status, String destination, String sender
    ) {
        return switch (status) {
            case 1 -> String.join(
                "/", sender, destination, "notifications"
            ); // put the event in the send queue
            default -> String.join(
                "/",
                sender,
                destination, /* separator belongs to the last argument */
                "drafts"
            );
        };
    }

    String message() {
        return """
            The golden line is deliberately much longer than the configured code width. Keep every character.
            """;
    }
}
