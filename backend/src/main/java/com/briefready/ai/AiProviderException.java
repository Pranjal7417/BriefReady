package com.briefready.ai;

/**
 * Runtime exception raised when an {@link AiProvider} fails to produce a valid brief analysis.
 */
public class AiProviderException extends RuntimeException {

    private final boolean retryable;

    public AiProviderException(String message) {
        this(message, false, null);
    }

    public AiProviderException(String message, Throwable cause) {
        this(message, false, cause);
    }

    public AiProviderException(String message, boolean retryable) {
        this(message, retryable, null);
    }

    public AiProviderException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
