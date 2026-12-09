void main() {
    result(4);
}

int result() {
    return 1;
}

int result(int value) {
    return value + offset();
}

int offset() {
    return 2;
}
