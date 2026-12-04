package io.github.nlhomme.coolifymc.core;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the client against a fake Coolify API on localhost. */
class CoolifyClientTest {
    private HttpServer server;
    private CoolifyClient client;
    private final Map<String, String> bodies = new ConcurrentHashMap<>();
    private final Map<String, Integer> codes = new ConcurrentHashMap<>();
    private final List<String> calls = new CopyOnWriteArrayList<>();
    private final List<String> auth = new CopyOnWriteArrayList<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String key = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            calls.add(key);
            auth.add(exchange.getRequestHeaders().getFirst("Authorization"));
            String body = bodies.getOrDefault(key, "{\"message\":\"Not found.\"}");
            int code = codes.getOrDefault(key, bodies.containsKey(key) ? 200 : 404);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(code, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        client = new CoolifyClient("http://127.0.0.1:" + server.getAddress().getPort() + "/", "test-token");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void listsResourcesWithKindAndState() {
        bodies.put("GET /api/v1/resources", """
                [{"uuid":"app1","name":"My Web App","type":"application","status":"running:healthy","id":3},
                 {"uuid":"svc1","name":"plausible","type":"service","status":"exited:unhealthy"},
                 {"uuid":"db1","name":"pg","type":"standalone-postgresql","status":"running:unhealthy"}]""");
        List<Resource> list = client.resources().join();
        assertEquals(3, list.size());
        assertEquals(Resource.Kind.APPLICATION, list.get(0).kind());
        assertEquals(Resource.State.RUNNING, list.get(0).state());
        assertEquals("my-web-app", list.get(0).slug());
        assertEquals(Resource.Kind.SERVICE, list.get(1).kind());
        assertEquals(Resource.State.STOPPED, list.get(1).state());
        assertEquals(Resource.Kind.DATABASE, list.get(2).kind());
        assertEquals(Resource.State.DEGRADED, list.get(2).state());
        assertEquals("Bearer test-token", auth.get(0));
    }

    @Test
    void deployReturnsDeploymentUuid() {
        bodies.put("POST /api/v1/deploy?uuid=app1&force=false", """
                {"deployments":[{"message":"Application My Web App deployment queued.",
                "resource_uuid":"app1","deployment_uuid":"dep42"}]}""");
        CoolifyClient.ActionResult r = client.deploy("app1", false).join();
        assertEquals("dep42", r.deploymentUuid());
        assertTrue(r.message().contains("queued"));
    }

    @Test
    void startAndStopUseTheResourceKind() {
        bodies.put("POST /api/v1/services/svc1/start", "{\"message\":\"Service starting request queued.\"}");
        bodies.put("POST /api/v1/databases/db1/stop", "{\"message\":\"Database stopping request queued.\"}");
        Resource svc = new Resource("svc1", "s", "service", "exited");
        Resource db = new Resource("db1", "d", "standalone-redis", "running");
        assertTrue(client.action(svc, CoolifyClient.Action.START).join().message().contains("starting"));
        assertTrue(client.action(db, CoolifyClient.Action.STOP).join().message().contains("stopping"));
        assertEquals(List.of("POST /api/v1/services/svc1/start", "POST /api/v1/databases/db1/stop"), calls);
    }

    @Test
    void parsesDeploymentLogsStoredAsAJsonString() {
        bodies.put("GET /api/v1/deployments/dep42", """
                {"deployment_uuid":"dep42","application_name":"web","status":"finished",
                 "logs":"[{\\"command\\":null,\\"output\\":\\"Starting deployment\\",\\"type\\":\\"stdout\\",\\"timestamp\\":\\"2026-12-04T08:00:00Z\\",\\"hidden\\":false,\\"batch\\":1},{\\"command\\":\\"docker build\\",\\"output\\":\\"secret debug\\",\\"type\\":\\"stdout\\",\\"hidden\\":true,\\"batch\\":1},{\\"output\\":\\"\\\\u001b[31mfailed step\\",\\"type\\":\\"stderr\\",\\"hidden\\":false}]"}""");
        Deployment d = client.deployment("dep42").join();
        assertTrue(d.isDone());
        assertTrue(d.logsVisible());
        assertEquals(3, d.logs().size());
        assertEquals(List.of("Starting deployment", "! failed step"), LogFormatter.deploymentLines(d));
    }

    @Test
    void deploymentWithoutLogsField() {
        bodies.put("GET /api/v1/deployments/dep1", "{\"deployment_uuid\":\"dep1\",\"status\":\"in_progress\"}");
        Deployment d = client.deployment("dep1").join();
        assertFalse(d.logsVisible());
        assertFalse(d.isDone());
    }

    @Test
    void applicationDeploymentsReadsTheWrappedList() {
        bodies.put("GET /api/v1/deployments/applications/app1?skip=0&take=5", """
                {"count":2,"deployments":[{"deployment_uuid":"a","status":"finished"},
                {"deployment_uuid":"b","status":"failed"}]}""");
        List<Deployment> list = client.applicationDeployments("app1", 5).join();
        assertEquals(2, list.size());
        assertEquals("failed", list.get(1).status());
    }

    @Test
    void serviceLogsNeedASubService() {
        bodies.put("GET /api/v1/services/svc1", """
                {"uuid":"svc1","applications":[{"name":"plausible"}],"databases":[{"name":"plausible_db"}]}""");
        bodies.put("GET /api/v1/services/svc1/logs?lines=50&sub_service_name=plausible", "{\"logs\":\"line1\\nline2\"}");
        Resource svc = new Resource("svc1", "s", "service", "running");
        assertEquals(List.of("plausible", "plausible_db"), client.serviceParts("svc1").join());
        assertEquals("line1\nline2", client.runtimeLogs(svc, 50, "plausible").join());
        CompletionException e = assertThrows(CompletionException.class,
                () -> client.runtimeLogs(svc, 50, null).join());
        assertInstanceOf(CoolifyException.class, e.getCause());
    }

    @Test
    void httpErrorsCarryStatusAndMessage() {
        bodies.put("GET /api/v1/resources", "{\"message\":\"Missing required permissions: read\"}");
        codes.put("GET /api/v1/resources", 403);
        CompletionException e = assertThrows(CompletionException.class, () -> client.resources().join());
        CoolifyException ce = assertInstanceOf(CoolifyException.class, e.getCause());
        assertEquals(403, ce.status());
        assertTrue(ce.describe().contains("Missing required permissions: read"));
    }

    @Test
    void unreachableServerGivesStatusZero() {
        CoolifyClient dead = new CoolifyClient("http://127.0.0.1:1", "t");
        CompletionException e = assertThrows(CompletionException.class, () -> dead.version().join());
        assertEquals(0, assertInstanceOf(CoolifyException.class, e.getCause()).status());
    }
}
