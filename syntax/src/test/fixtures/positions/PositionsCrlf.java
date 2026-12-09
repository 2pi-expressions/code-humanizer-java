package positions;

class PositionsCrlf {
	void tabs(int x) {
		if (x > 0)
			call("😀 before a call");
		String s = "😀😀"; call(s);
		for (int i = 0; i < x; i++) call("\t");
	}

	void call(String s) {
	}
}
