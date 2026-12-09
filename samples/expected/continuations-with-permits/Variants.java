sealed interface Variants
permits
    PlainVariant,
    TaggedVariant
{
}

final class PlainVariant implements Variants {
}

final class TaggedVariant implements Variants {
    void activate(boolean ready, int[] counts) {
        if (ready)
            mark(1);
        else
            while (ready)
                mark(2);

        for (int count : counts)
            mark(count);

        do
            mark(0);
        while (ready);

        label:
        mark(3);
    }

    void mark(int value) {}
}

enum Flag {
    CHOSEN;

    {
        int count = 1;
    }
}

@Dimension(
    {
        1, 2
    }
)
record Samples(int value) {}

@interface Dimension {
    int[] value();
}
