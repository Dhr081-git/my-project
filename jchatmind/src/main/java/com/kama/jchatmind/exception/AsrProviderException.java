package com.kama.jchatmind.exception;

public class AsrProviderException extends RuntimeException {

    private final boolean retryable;

    public AsrProviderException(String message) {
        this(message, true, null);
    }

    public AsrProviderException(String message, Throwable cause) {
        this(message, true, cause);
    }

    public AsrProviderException(String message, boolean retryable) {
        this(message, retryable, null);
    }

    public AsrProviderException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
