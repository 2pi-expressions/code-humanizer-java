class Context {
    Object scope = log.with(
        "requestId",
        "request-42",
        "transactionId",
        "transaction-7"
    ).openScope("transaction");
}
