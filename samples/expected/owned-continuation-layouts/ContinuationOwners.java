class ContinuationOwners
extends
    Object
implements
     Comparable<ContinuationOwners>
{
    @Override public int compareTo(ContinuationOwners other) { return 0; }

    void note() { }

    void choices(boolean active, Integer value, int[] input) {
        if (active)
            note();
        else if (value != null)

            value.toString()
            .isEmpty();

        else
            value = Integer.valueOf(
                3);
        for (int item : input)

            System.out
            .println(item);

        while (active)

            active = value != null
            && value > 0;

        do
            value = Integer.valueOf(
                5);
        while (value < 0);
    }
}
