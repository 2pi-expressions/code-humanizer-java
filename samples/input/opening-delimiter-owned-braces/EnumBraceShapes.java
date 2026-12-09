@Arrays(
    {
        "one",
        "two"
    }
)
enum EnumBraceShapes
{
    FIRST
    {
        int code() { return 1; }
    };
    {
        calculate();
    }

    EnumBraceShapes()
    {
        calculate();
    }

    private boolean ready;

    void calculate() {
        if (ready)
        {
            calculate();
        }
    }
}
@interface Arrays {
    String[] value();
}
