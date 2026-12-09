class Schedule {
    int planned  =  1;
    int reserve  =  2;

    int count(int input) {
        return input   +   planned /* pending review */   + reserve;
    }
}
