class DeliveryRegions {
    static void deliver(String... regions) {}

    void send() {
        deliver(
            "Northwest region",
            "Northeast region",
            "Central region");
    }
}
