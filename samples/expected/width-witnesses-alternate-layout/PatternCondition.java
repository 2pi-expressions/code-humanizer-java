class PatternCondition {
    record Level(int value) { }
    record Segment(
        Level start, int end
    ) { }

    int points(Object input) {
        return switch(input){
            case Level(
                int score
            ) when score>0->score;
            case Level(_)->0;
            case Segment(
                Level(_), int end
            ) when end>0->end;
            case Segment(_, _)->0;
            case null, default->-1;
        };
    }

    boolean isLevel(Object input) {
        return input instanceof Level(\u005f /* note */ );
    }
}
