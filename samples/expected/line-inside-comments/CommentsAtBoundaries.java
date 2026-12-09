class CommentsAtBoundaries {
    /*
     * A non-documentation note.
     */ /**
          * Reports the number currently queued.
          * @return the count
          */
    int queued() {
        return 4;
    }
    
    Runnable closeThroughComment() {
        return () -> {
        
            /* This comment starts on the closing line. */ };
    }
}
