class ReportBlocks {
  void store(int day) {
    Object result = switch (day) {
      case 1 ->
          new Object() { int slot = day; };
      case 2 -> {
        yield """
            the tabs in this block remain part of the source
            """;
        }
      default ->
        day;
        };

    // Dispatch starts after the note.
    Runnable dispatch = () -> {
        store(day + 1); }; // retain the completion note
    dispatch.run();
  }

  void send(int code) {
    label:
      // If the switch is empty, continue to the notification.
      switch (code) {
        case 1:
        case 2:
            break label;
        default:
            return;
        }
  }
}
