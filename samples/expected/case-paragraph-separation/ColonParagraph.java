class ColonParagraph {
    int select(int key, int offset, int width) {
        switch (key) {
            case 1:
                offset = offset
                + width;

                return offset;
            default: {
                return width;
            }
        }
    }
}
