abstract class CommentedHeaders implements
    AutoCloseable,
    Runnable /* The last interface is required by the worker. */ {
        void allocate(
            int size /* measured in bytes */
        ) {
            process(size);
        }
    }
