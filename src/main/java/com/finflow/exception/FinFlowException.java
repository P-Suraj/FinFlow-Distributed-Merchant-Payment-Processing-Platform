package com.finflow.exception;

public class FinFlowException extends RuntimeException {
    public FinFlowException(String message) {
        super(message);
    }

    public FinFlowException(String message, Throwable cause) {
        super(message, cause);
    }
}
