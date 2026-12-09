package example.channels.spi;

public interface Channel {
    int id();

    final class Local implements Channel {
        @Override public int id() { return 1; }
    }

    final class Remote implements Channel {
        @Override public int id() { return 2; }
    }
}
