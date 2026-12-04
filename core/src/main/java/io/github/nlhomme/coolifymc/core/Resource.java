package io.github.nlhomme.coolifymc.core;

import java.util.Locale;

/**
 * One Coolify resource, as returned by {@code GET /api/v1/resources}.
 *
 * @param uuid   resource UUID
 * @param name   display name
 * @param type   {@code application}, {@code service}, or {@code standalone-<engine>} for databases
 * @param status container status, for example {@code running:healthy} or {@code exited:unhealthy}
 */
public record Resource(String uuid, String name, String type, String status) {

    /** The API family of the resource, which picks the URL prefix for start, stop and logs. */
    public enum Kind {
        APPLICATION("applications"),
        SERVICE("services"),
        DATABASE("databases"),
        UNKNOWN("");

        private final String path;

        Kind(String path) {
            this.path = path;
        }

        /** The URL segment, for example {@code applications}. */
        public String path() {
            return path;
        }
    }

    /** A coarse state, used to color lamps and set levers. */
    public enum State { RUNNING, STARTING, STOPPED, DEGRADED, UNKNOWN }

    public Kind kind() {
        if (type == null) {
            return Kind.UNKNOWN;
        }
        if (type.equals("application")) {
            return Kind.APPLICATION;
        }
        if (type.equals("service")) {
            return Kind.SERVICE;
        }
        if (type.startsWith("standalone-")) {
            return Kind.DATABASE;
        }
        return Kind.UNKNOWN;
    }

    /**
     * Maps the Coolify status string to a {@link State}. The part before the colon is the
     * container state and the part after it is the health.
     */
    public State state() {
        if (status == null || status.isBlank()) {
            return State.UNKNOWN;
        }
        String s = status.toLowerCase(Locale.ROOT);
        String main = s.contains(":") ? s.substring(0, s.indexOf(':')) : s;
        String health = s.contains(":") ? s.substring(s.indexOf(':') + 1) : "";
        if (main.startsWith("running")) {
            return health.contains("unhealthy") ? State.DEGRADED : State.RUNNING;
        }
        if (main.startsWith("degraded")) {
            return State.DEGRADED;
        }
        if (main.startsWith("starting") || main.startsWith("restarting")) {
            return State.STARTING;
        }
        if (main.startsWith("exited") || main.startsWith("stopped") || main.startsWith("dead")) {
            return State.STOPPED;
        }
        return State.UNKNOWN;
    }

    /** A command-friendly name: lower case, whitespace replaced with dashes. */
    public String slug() {
        return slug(name);
    }

    public static String slug(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "-");
    }
}
