package io.github.nlhomme.coolifymc.plugin;

import io.github.nlhomme.coolifymc.core.Deployment;
import io.github.nlhomme.coolifymc.core.Resource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What the plugin knows about Coolify, refreshed by the poller. Main thread only. */
public final class StateCache {

    /** A deployment this plugin queued, followed until it ends. */
    public record Tracked(String deploymentUuid, String resourceUuid, UUID player) {
    }

    /** A start or stop sent from a lever: the lever keeps this position until Coolify agrees or time runs out. */
    public record PendingPower(boolean running, long untilMillis) {
    }

    private Map<String, Resource> resources = new LinkedHashMap<>();
    private Set<String> deployingNames = new HashSet<>();
    private final Map<String, Tracked> tracked = new LinkedHashMap<>();
    private final Map<String, PendingPower> pending = new HashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private String lastError;
    private boolean loaded;

    public void update(List<Resource> list, List<Deployment> running) {
        Map<String, Resource> map = new LinkedHashMap<>();
        for (Resource r : list) {
            if (r.uuid() != null) {
                map.put(r.uuid(), r);
            }
        }
        resources = map;
        Set<String> names = new HashSet<>();
        if (running != null) {
            for (Deployment d : running) {
                if (d.applicationName() != null) {
                    names.add(d.applicationName());
                }
            }
        }
        deployingNames = names;
        lastError = null;
        loaded = true;
    }

    public void error(String message) {
        lastError = message;
    }

    public String lastError() {
        return lastError;
    }

    public boolean loaded() {
        return loaded;
    }

    public Collection<Resource> resources() {
        return resources.values();
    }

    public Resource byUuid(String uuid) {
        return resources.get(uuid);
    }

    /** Finds a resource by UUID, exact name, or slug (lower case, spaces as dashes). */
    public Resource find(String query) {
        if (query == null) {
            return null;
        }
        Resource r = resources.get(query);
        if (r != null) {
            return r;
        }
        String slug = Resource.slug(query);
        for (Resource candidate : resources.values()) {
            if (query.equalsIgnoreCase(candidate.name()) || slug.equals(candidate.slug())) {
                return candidate;
            }
        }
        return null;
    }

    public List<String> slugs() {
        List<String> out = new ArrayList<>();
        for (Resource r : resources.values()) {
            out.add(r.slug());
        }
        return out;
    }

    /** True while Coolify lists a running deployment for the resource, or one this plugin queued. */
    public boolean deploying(Resource r) {
        if (r == null) {
            return false;
        }
        if (deployingNames.contains(r.name())) {
            return true;
        }
        for (Tracked t : tracked.values()) {
            if (t.resourceUuid().equals(r.uuid())) {
                return true;
            }
        }
        return false;
    }

    /** The state to show: STARTING while deploying, otherwise the container state. */
    public Resource.State shownState(Resource r) {
        if (r == null) {
            return Resource.State.UNKNOWN;
        }
        if (deploying(r)) {
            return Resource.State.STARTING;
        }
        return r.state();
    }

    public void track(Tracked t) {
        tracked.put(t.deploymentUuid(), t);
    }

    public Collection<Tracked> tracked() {
        return List.copyOf(tracked.values());
    }

    public void untrack(String deploymentUuid) {
        tracked.remove(deploymentUuid);
    }

    public void setPending(String resourceUuid, PendingPower p) {
        pending.put(resourceUuid, p);
    }

    /** The pending lever position, or null when there is none or it expired. */
    public PendingPower pending(String resourceUuid) {
        PendingPower p = pending.get(resourceUuid);
        if (p != null && p.untilMillis() < System.currentTimeMillis()) {
            pending.remove(resourceUuid);
            return null;
        }
        return p;
    }

    public void clearPending(String resourceUuid) {
        pending.remove(resourceUuid);
    }

    /**
     * Starts a cooldown for an action on a resource.
     *
     * @return the seconds left when a cooldown is still running, or 0 when the action may go ahead
     */
    public long tryCooldown(String key, long seconds) {
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(key);
        if (until != null && until > now) {
            return Math.max(1, (until - now) / 1000);
        }
        cooldowns.put(key, now + seconds * 1000);
        return 0;
    }

    public static String label(Resource.State state) {
        return switch (state) {
            case RUNNING -> "running";
            case STARTING -> "deploying";
            case DEGRADED -> "unhealthy";
            case STOPPED -> "stopped";
            case UNKNOWN -> "unknown";
        };
    }

    public static String kindLabel(Resource r) {
        return switch (r.kind()) {
            case APPLICATION -> "app";
            case SERVICE -> "service";
            case DATABASE -> r.type() == null ? "db" : r.type().replace("standalone-", "").toLowerCase(Locale.ROOT);
            case UNKNOWN -> "?";
        };
    }
}
