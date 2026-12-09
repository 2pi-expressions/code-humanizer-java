class ArrayContinuations
{
    int[] slots =
    {
        1, 2
    };

    void receive(int count)
    {
        if (count > 0)
        {
            slots[0] = count;
        }
        else
        {
            slots[0] = 0;
        }
    }
}
