; // A leading comment survives.
enum Punctuation {
    FIRST,
    ; ;
    ; ;
    int value; /* The field ends here. */ ;
    /* A comment before the semicolon. */ ;
    ; // A comment after the semicolon.
    /* A comment
         on two lines. */ ;

    void take(int key) {
        ;
        while (key < 1);
        switch (key) {
            case 0:
                ;
                break;
            default:
                break;
        }
    }
}
class Spare { ; }
interface Tags { ; }
@interface Marker { ; }
record Mark(int value) { ; }
;