package com.finflow.exception;

public class IdempotencyConflictException extends FinFlowException {
    public IdempotencyConflictException(String message) {
        super(message);
    }
}
