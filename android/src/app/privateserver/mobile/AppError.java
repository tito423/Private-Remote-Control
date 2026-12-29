package app.privateserver.mobile;

import java.io.IOException;

/** Carries an app string to the UI that will display it. */
final class AppError extends IOException {
    final int resource;
    final Object[] arguments;

    AppError(int resource, Object... arguments) {
        this.resource = resource;
        this.arguments = arguments;
    }

    AppError(int resource, Throwable cause) {
        super(cause);
        this.resource = resource;
        this.arguments = new Object[0];
    }

    static final class InvalidInput extends IllegalArgumentException {
        final int resource;

        InvalidInput(int resource) {
            this.resource = resource;
        }
    }

    static final class ServerResponse extends IOException {
        final int code;
        final String reason;
        final String category;
        final Boolean retryable;

        ServerResponse(int code, String message) {
            this(code, message, "", "", null);
        }

        ServerResponse(int code, String message, String reason, String category, Boolean retryable) {
            super(message);
            this.code = code;
            this.reason = reason == null ? "" : reason;
            this.category = category == null ? "" : category;
            this.retryable = retryable;
        }
    }
}
