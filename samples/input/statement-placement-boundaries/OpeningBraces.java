class OpeningBraces {
    Object object() {
        return new Object()
        {
            @Override
            public String toString() {
                return "fixture";
            }
        };
    }

    int[] array() {
        int[] result = new int[]
        {
            1, 2, 3
        };
        return result;
    }
}
