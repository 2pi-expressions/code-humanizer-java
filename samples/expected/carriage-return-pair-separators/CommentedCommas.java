import java.util.Map;
class CommentedCommas {
    Map<String, Integer> shortNotes = Map.of(
        "short" /* retained label */ ,
        1,
        "longer",
            2
    );
    Map<String, Integer> wrappedNotes = Map.of(
        "short" /* retained label           for the first key */ ,
        1,
        "longer", 2
    );
}
