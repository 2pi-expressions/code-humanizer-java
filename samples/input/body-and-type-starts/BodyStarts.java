class BodyStarts implements
    Comparable<BodyStarts>,
    java.io.Serializable {
    @Override
    public int compareTo(BodyStarts other)
    {
        return 0;
    }

    int read(int[] source)
    {
        {
            for (int item : source)
            {
                if (item > 1)
                {
                    return item;
                }
            }
        }
        return 0;
    }

    void update()
    {
        switch (3)
        {
            case 3 ->
            {
                work();
            }
            default -> work();
        }
    }

    private void work() {}
}
