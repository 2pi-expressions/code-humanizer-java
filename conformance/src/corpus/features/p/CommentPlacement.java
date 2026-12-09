package p;

import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** Comments between the tokens of declarations and expressions. */
class CommentPlacement {
    int /* a */ value /* b */ = /* c */ 1 /* d */;
    List</* e */ String> names;
    int[/* f */] numbers;
    @SuppressWarnings(/* g */ "unused" /* h */) Map</* i */ String /* j */, /* k */ Integer /* l */> map;
    Object chained = ( /* m */ Object ) "" /* n */ . /* o */ toString();
    IntUnaryOperator identity = x -> /* p */ x;
    @ /* q */ Deprecated int deprecated;

    void empty(/* r */) /* s */ {
    }
}
