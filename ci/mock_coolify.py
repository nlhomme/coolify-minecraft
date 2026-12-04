"""A tiny fake Coolify API for the CI smoke test. Logs every request to stdout."""
import json
import sys
from http.server import BaseHTTPRequestHandler, HTTPServer

RESOURCES = [
    {"uuid": "app1", "name": "Web App", "type": "application", "status": "running:healthy"},
    {"uuid": "svc1", "name": "plausible", "type": "service", "status": "exited:unhealthy"},
    {"uuid": "db1", "name": "pg", "type": "standalone-postgresql", "status": "running:healthy"},
]
LOGS = json.dumps([{"command": None, "output": "Starting deployment", "type": "stdout", "hidden": False}])
ROUTES = {
    ("GET", "/api/v1/version"): "4.0.0-mock",
    ("GET", "/api/v1/resources"): RESOURCES,
    ("GET", "/api/v1/deployments"): [],
    ("POST", "/api/v1/deploy?uuid=app1&force=false"): {
        "deployments": [{"message": "Application Web App deployment queued.", "resource_uuid": "app1", "deployment_uuid": "dep1"}]},
    ("GET", "/api/v1/deployments/dep1"): {"deployment_uuid": "dep1", "application_name": "Web App", "status": "finished", "logs": LOGS},
    ("POST", "/api/v1/services/svc1/start"): {"message": "Service starting request queued."},
    ("GET", "/api/v1/databases/db1/logs?lines=15"): {"logs": "db ready to accept connections"},
}


class Handler(BaseHTTPRequestHandler):
    def handle_any(self, method):
        auth = self.headers.get("Authorization")
        print(f"MOCK {method} {self.path} auth={'ok' if auth == 'Bearer ci-token' else auth}", flush=True)
        body = ROUTES.get((method, self.path))
        code = 200 if body is not None else 404
        if body is None:
            body = {"message": "Not found."}
        data = body.encode() if isinstance(body, str) else json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        self.handle_any("GET")

    def do_POST(self):
        self.handle_any("POST")

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    HTTPServer(("127.0.0.1", int(sys.argv[1]) if len(sys.argv) > 1 else 8081), Handler).serve_forever()
