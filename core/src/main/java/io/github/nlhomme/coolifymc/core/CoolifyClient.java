package io.github.nlhomme.coolifymc.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * A small asynchronous client for the Coolify API v1.
 *
 * <p>Every call returns a {@link CompletableFuture} that completes on an HTTP client thread,
 * never on the Minecraft main thread. A failed call completes exceptionally with a
 * {@link CoolifyException}.
 *
 * <p>Token abilities: {@code read} for resources and deployments, {@code deploy} for deploy,
 * start, stop and restart, {@code read:sensitive} for runtime logs and deployment logs.
 */
public final class CoolifyClient {
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final URI api;
    private final String token;
    private final HttpClient http;

    /**
     * @param baseUrl the Coolify URL without {@code /api/v1}, for example {@code http://coolify:8080}
     * @param token   an API token
     */
    public CoolifyClient(String baseUrl, String token) {
        Objects.requireNonNull(baseUrl, "baseUrl");
        Objects.requireNonNull(token, "token");
        String trimmed = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.api = URI.create(trimmed + "/api/v1/");
        this.token = token;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    /** {@code GET /version}: checks the URL and the token. */
    public CompletableFuture<String> version() {
        return send("GET", "version", null).thenApply(String::trim);
    }

    /** {@code GET /resources}: applications, services and standalone databases with their status. */
    public CompletableFuture<List<Resource>> resources() {
        return getJson("resources").thenApply(json -> {
            List<Resource> list = new ArrayList<>();
            for (JsonElement e : array(json)) {
                JsonObject o = e.getAsJsonObject();
                list.add(new Resource(str(o, "uuid"), str(o, "name"), str(o, "type"), str(o, "status")));
            }
            return list;
        });
    }

    /**
     * {@code POST /deploy?uuid=}: redeploys an application, or starts a service or database.
     *
     * @return the deployment UUID for an application, or null for services and databases
     */
    public CompletableFuture<ActionResult> deploy(String uuid, boolean force) {
        String path = "deploy?uuid=" + enc(uuid) + "&force=" + force;
        return postJson(path).thenApply(json -> {
            JsonObject o = json.getAsJsonObject();
            JsonArray deployments = o.has("deployments") ? o.getAsJsonArray("deployments") : new JsonArray();
            if (deployments.isEmpty()) {
                return new ActionResult(str(o, "message"), null);
            }
            JsonObject d = deployments.get(0).getAsJsonObject();
            return new ActionResult(str(d, "message"), str(d, "deployment_uuid"));
        });
    }

    /**
     * {@code POST /{applications|services|databases}/{uuid}/{start|stop|restart}}.
     */
    public CompletableFuture<ActionResult> action(Resource resource, Action action) {
        if (resource.kind() == Resource.Kind.UNKNOWN) {
            return CompletableFuture.failedFuture(
                    new CoolifyException(0, "Unknown resource type: " + resource.type()));
        }
        String path = resource.kind().path() + "/" + enc(resource.uuid()) + "/" + action.path();
        return postJson(path).thenApply(json -> {
            JsonObject o = json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
            return new ActionResult(str(o, "message"), str(o, "deployment_uuid"));
        });
    }

    /** {@code GET /deployments}: deployments that are queued or running right now. */
    public CompletableFuture<List<Deployment>> runningDeployments() {
        return getJson("deployments").thenApply(json -> {
            List<Deployment> list = new ArrayList<>();
            for (JsonElement e : array(json)) {
                list.add(parseDeployment(e.getAsJsonObject()));
            }
            return list;
        });
    }

    /** {@code GET /deployments/{uuid}}: one deployment, with its log when the token may read it. */
    public CompletableFuture<Deployment> deployment(String deploymentUuid) {
        return getJson("deployments/" + enc(deploymentUuid))
                .thenApply(json -> parseDeployment(json.getAsJsonObject()));
    }

    /** {@code GET /deployments/applications/{uuid}?take=}: the latest deployments of an application. */
    public CompletableFuture<List<Deployment>> applicationDeployments(String applicationUuid, int take) {
        return getJson("deployments/applications/" + enc(applicationUuid) + "?skip=0&take=" + take)
                .thenApply(json -> {
                    JsonArray arr = json.isJsonObject() && json.getAsJsonObject().has("deployments")
                            ? json.getAsJsonObject().getAsJsonArray("deployments")
                            : array(json);
                    List<Deployment> list = new ArrayList<>();
                    for (JsonElement e : arr) {
                        list.add(parseDeployment(e.getAsJsonObject()));
                    }
                    return list;
                });
    }

    /**
     * {@code GET /services/{uuid}}: the names of the service's applications and databases, which
     * {@link #runtimeLogs} needs as {@code subService}.
     */
    public CompletableFuture<List<String>> serviceParts(String serviceUuid) {
        return getJson("services/" + enc(serviceUuid)).thenApply(json -> {
            List<String> names = new ArrayList<>();
            JsonObject o = json.getAsJsonObject();
            for (String key : List.of("applications", "databases")) {
                if (o.has(key) && o.get(key).isJsonArray()) {
                    for (JsonElement e : o.getAsJsonArray(key)) {
                        String n = str(e.getAsJsonObject(), "name");
                        if (n != null) {
                            names.add(n);
                        }
                    }
                }
            }
            return names;
        });
    }

    /**
     * {@code GET /{kind}/{uuid}/logs?lines=}: the container logs of a resource.
     *
     * @param subService for a service, the name of one of its parts (see {@link #serviceParts});
     *                   ignored for applications and databases
     */
    public CompletableFuture<String> runtimeLogs(Resource resource, int lines, String subService) {
        if (resource.kind() == Resource.Kind.UNKNOWN) {
            return CompletableFuture.failedFuture(
                    new CoolifyException(0, "Unknown resource type: " + resource.type()));
        }
        StringBuilder path = new StringBuilder(resource.kind().path())
                .append('/').append(enc(resource.uuid())).append("/logs?lines=").append(lines);
        if (resource.kind() == Resource.Kind.SERVICE) {
            if (subService == null || subService.isBlank()) {
                return CompletableFuture.failedFuture(
                        new CoolifyException(0, "A service needs the name of one of its parts."));
            }
            path.append("&sub_service_name=").append(enc(subService));
        }
        return getJson(path.toString()).thenApply(json -> {
            JsonObject o = json.getAsJsonObject();
            return o.has("logs") && !o.get("logs").isJsonNull() ? o.get("logs").getAsString() : "";
        });
    }

    // ---------------------------------------------------------------- parsing

    static Deployment parseDeployment(JsonObject o) {
        List<Deployment.LogEntry> entries = new ArrayList<>();
        boolean visible = o.has("logs") && !o.get("logs").isJsonNull();
        if (visible) {
            entries = parseLogs(o.get("logs"));
        }
        return new Deployment(
                str(o, "deployment_uuid"),
                str(o, "application_id"),
                str(o, "application_name"),
                str(o, "status"),
                str(o, "commit"),
                str(o, "commit_message"),
                str(o, "created_at"),
                visible,
                entries);
    }

    /**
     * Coolify stores the deployment log as a JSON array encoded in a string, with entries such as
     * {@code {"command":..,"output":..,"type":"stdout","timestamp":..,"hidden":false,"batch":1}}.
     * A log that is already an array is accepted too.
     */
    static List<Deployment.LogEntry> parseLogs(JsonElement logs) {
        List<Deployment.LogEntry> entries = new ArrayList<>();
        JsonElement parsed = logs;
        if (logs.isJsonPrimitive()) {
            String raw = logs.getAsString();
            if (raw.isBlank()) {
                return entries;
            }
            try {
                parsed = JsonParser.parseString(raw);
            } catch (JsonParseException e) {
                entries.add(new Deployment.LogEntry(null, raw, "stdout", null, false));
                return entries;
            }
        }
        if (!parsed.isJsonArray()) {
            return entries;
        }
        for (JsonElement e : parsed.getAsJsonArray()) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject o = e.getAsJsonObject();
            boolean hidden = o.has("hidden") && o.get("hidden").isJsonPrimitive()
                    && o.get("hidden").getAsBoolean();
            entries.add(new Deployment.LogEntry(
                    str(o, "command"), str(o, "output"), str(o, "type"), str(o, "timestamp"), hidden));
        }
        return entries;
    }

    // ---------------------------------------------------------------- HTTP

    private CompletableFuture<JsonElement> getJson(String path) {
        return send("GET", path, null).thenApply(CoolifyClient::parse);
    }

    private CompletableFuture<JsonElement> postJson(String path) {
        return send("POST", path, "").thenApply(CoolifyClient::parse);
    }

    private CompletableFuture<String> send(String method, String path, String body) {
        HttpRequest.Builder b = HttpRequest.newBuilder(api.resolve(path))
                .timeout(TIMEOUT)
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json");
        if ("POST".equals(method)) {
            b.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body == null ? "" : body));
        } else {
            b.GET();
        }
        return http.sendAsync(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((resp, err) -> {
                    if (err != null) {
                        Throwable cause = err instanceof CompletionException && err.getCause() != null
                                ? err.getCause() : err;
                        throw new CoolifyException("Cannot reach Coolify: " + cause, cause);
                    }
                    int code = resp.statusCode();
                    if (code < 200 || code >= 300) {
                        throw new CoolifyException(code, errorMessage(resp.body()));
                    }
                    return resp.body();
                });
    }

    private static String errorMessage(String body) {
        if (body == null || body.isBlank()) {
            return "(empty body)";
        }
        try {
            JsonElement e = JsonParser.parseString(body);
            if (e.isJsonObject() && e.getAsJsonObject().has("message")) {
                return e.getAsJsonObject().get("message").getAsString();
            }
        } catch (RuntimeException ignored) {
            // Not JSON: fall back to the raw body.
        }
        return body.length() > 200 ? body.substring(0, 200) + "…" : body;
    }

    private static JsonElement parse(String body) {
        try {
            return JsonParser.parseString(body);
        } catch (JsonParseException e) {
            throw new CoolifyException(0, "Coolify returned something that is not JSON: "
                    + (body.length() > 120 ? body.substring(0, 120) + "…" : body));
        }
    }

    private static JsonArray array(JsonElement json) {
        if (json.isJsonArray()) {
            return json.getAsJsonArray();
        }
        throw new CoolifyException(0, "Expected a JSON array from Coolify");
    }

    private static String str(JsonObject o, String key) {
        if (o == null || !o.has(key) || o.get(key).isJsonNull()) {
            return null;
        }
        JsonElement e = o.get(key);
        return e.isJsonPrimitive() ? e.getAsString() : e.toString();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    /** start, stop or restart. */
    public enum Action {
        START("start"), STOP("stop"), RESTART("restart");

        private final String path;

        Action(String path) {
            this.path = path;
        }

        public String path() {
            return path;
        }
    }

    /**
     * The answer to deploy, start, stop or restart.
     *
     * @param deploymentUuid set when Coolify queued an application deployment
     */
    public record ActionResult(String message, String deploymentUuid) {
    }
}
