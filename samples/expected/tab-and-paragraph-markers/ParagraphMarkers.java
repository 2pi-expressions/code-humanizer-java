class ParagraphMarkers {
	int choose(int key) {
		return switch (key) { /* selection */
			case 1 ->
			   sum(
				   key
			   + 1);

			default -> key;
		};
	}

	int sum(int number) { return number; }

	String text() {
		return String.valueOf("""
			The text keeps its indentation.
			""");
	}

	int labels(int fixed) {
		switch (fixed) {
			case 1: break;
			default: break;
		}
		return fixed;
	}
}
