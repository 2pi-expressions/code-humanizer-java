module example.channels {
    requires transitive static java.logging;
    exports example.channels.spi to java.base, java.logging;
    opens example.channels.spi to java.base, java.logging;
    uses example.channels.spi.Channel;
    provides example.channels.spi.Channel with example.channels.spi.Channel.Local, example.channels.spi.Channel.Remote;
}
