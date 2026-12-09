abstract class WrappedConditions {
    int retries;

    boolean send(Object target, boolean diagnostics) {
        if (
            target != null
            && target instanceof CharSequence currentTarget
            && currentTarget.length() > 0
        ) {
            store(currentTarget);
        }
        for (int attempt = 0; attempt < retries; attempt++) {
            enqueue(target + "-notification-" + attempt);
        }
        return (
            diagnostics
            ? sendWithDiagnostics(target)
            : sendWithoutDiagnostics(target)
        );
    }

    String describe(String path, int priority, String tenant) {
        return (
            "notification " + path + ':' + priority + '/' + tenant
            + " scheduled for delivery"
        );
    }

    abstract void store(CharSequence target);
    abstract void enqueue(String notification);
    abstract boolean sendWithDiagnostics(Object target);
    abstract boolean sendWithoutDiagnostics(Object target);
}
