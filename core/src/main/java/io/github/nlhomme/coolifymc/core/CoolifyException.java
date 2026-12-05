package io.github.nlhomme.coolifymc.core;

/** A failed Coolify API call. {@code status} is 0 when no HTTP answer arrived. */
public class CoolifyException extends RuntimeException {
    private final int status;

    public CoolifyException(int status, String message) {
        super(message);
        this.status = status;
    }

    public CoolifyException(String message, Throwable cause) {
        super(message, cause);
        this.status = 0;
    }

    public int status() {
        return status;
    }

    /** A short explanation for players, with a hint for the usual status codes. */
    public String describe() {
        String hint = switch (status) {
            case 0 -> "Coolify did not answer. Check COOLIFY_URL and the network.";
            case 401 -> "The token was rejected.";
            case 403 -> "Forbidden: the token lacks an ability, API access is off, or this IP is not allowed.";
            case 404 -> "Not found.";
            default -> "";
        };
        String base = status == 0 ? getMessage() : "HTTP " + status + ": " + getMessage();
        return hint.isEmpty() ? base : base + " (" + hint + ")";
    }
}
