package gh.ucc.smartroute.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import gh.ucc.smartroute.data.CampusDataLoader;
import gh.ucc.smartroute.data.RouteGeometryLoader;
import gh.ucc.smartroute.demo.AlgorithmDemo;
import gh.ucc.smartroute.graph.WeightedGraph;
import gh.ucc.smartroute.model.Location;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Lightweight browser-facing server. The same Java weighted graph and algorithms
 * power both the JavaFX desktop client and the deployed web client.
 */
public final class SmartRouteServer {
    private final WeightedGraph graph;
    private final Map<String, List<RouteGeometryLoader.Coordinate>> geometry;

    private SmartRouteServer() throws IOException {
        graph = CampusDataLoader.loadFromResources();
        geometry = RouteGeometryLoader.loadFromResources(graph);
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        SmartRouteServer application = new SmartRouteServer();
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/health", exchange -> sendJson(exchange, 200, "{\"status\":\"ok\",\"service\":\"UCC SmartRoute\"}"));
        server.createContext("/api/locations", application::locations);
        server.createContext("/api/route", application::route);
        server.createContext("/api/traversal", application::traversal);
        server.createContext("/api/demo", exchange -> sendJson(exchange, 200, "{\"report\":" + quote(AlgorithmDemo.createReport()) + "}"));
        server.createContext("/", application::staticFiles);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        System.out.println("UCC SmartRoute web server listening on port " + port);
    }

    private void locations(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"GET required\"}");
            return;
        }
        String json = graph.getLocations().stream()
                .map(location -> "{\"id\":" + quote(location.id())
                        + ",\"name\":" + quote(location.name())
                        + ",\"latitude\":" + location.latitude()
                        + ",\"longitude\":" + location.longitude() + "}")
                .collect(Collectors.joining(",", "[", "]"));
        sendJson(exchange, 200, json);
    }

    private void route(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"GET required\"}");
            return;
        }
        Map<String, String> query = queryParameters(exchange);
        String from = query.get("from");
        String to = query.get("to");
        if (from == null || to == null || from.isBlank() || to.isBlank()) {
            sendJson(exchange, 400, "{\"error\":\"Both from and to location IDs are required.\"}");
            return;
        }
        try {
            var result = graph.shortestPath(from, to);
            if (result.isEmpty()) {
                sendJson(exchange, 404, "{\"error\":\"No verified pedestrian route is available between these locations yet.\"}");
                return;
            }
            var route = result.get();
            List<Location> path = route.locations();
            String pathJson = path.stream().map(location -> "{\"id\":" + quote(location.id())
                    + ",\"name\":" + quote(location.name())
                    + ",\"latitude\":" + location.latitude()
                    + ",\"longitude\":" + location.longitude() + "}")
                    .collect(Collectors.joining(",", "[", "]"));
            String pointsJson = routePoints(path).stream()
                    .map(point -> "[" + point.latitude() + "," + point.longitude() + "]")
                    .collect(Collectors.joining(",", "[", "]"));
            sendJson(exchange, 200, "{\"distanceMetres\":" + route.totalDistanceMetres()
                    + ",\"locations\":" + pathJson + ",\"geometry\":" + pointsJson + "}");
        } catch (IllegalArgumentException exception) {
            sendJson(exchange, 400, "{\"error\":" + quote(exception.getMessage()) + "}");
        }
    }

    private List<RouteGeometryLoader.Coordinate> routePoints(List<Location> path) {
        java.util.ArrayList<RouteGeometryLoader.Coordinate> points = new java.util.ArrayList<>();
        Location first = path.get(0);
        points.add(new RouteGeometryLoader.Coordinate(first.latitude(), first.longitude()));
        for (int i = 0; i < path.size() - 1; i++) {
            Location from = path.get(i);
            Location to = path.get(i + 1);
            points.addAll(geometry.getOrDefault(RouteGeometryLoader.key(from.id(), to.id()), List.of()));
            points.add(new RouteGeometryLoader.Coordinate(to.latitude(), to.longitude()));
        }
        return points;
    }

    private void traversal(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"GET required\"}");
            return;
        }
        Map<String, String> query = queryParameters(exchange);
        String start = query.get("start");
        String algorithm = query.getOrDefault("algorithm", "bfs").toLowerCase();
        if (start == null || start.isBlank() || !(algorithm.equals("bfs") || algorithm.equals("dfs"))) {
            sendJson(exchange, 400, "{\"error\":\"Provide a start location and algorithm=bfs or algorithm=dfs.\"}");
            return;
        }
        try {
            List<Location> visited = algorithm.equals("bfs")
                    ? graph.breadthFirstSearch(start) : graph.depthFirstSearch(start);
            String items = visited.stream().map(location -> "{\"id\":" + quote(location.id())
                    + ",\"name\":" + quote(location.name()) + "}")
                    .collect(Collectors.joining(",", "[", "]"));
            sendJson(exchange, 200, "{\"algorithm\":" + quote(algorithm)
                    + ",\"visited\":" + items + "}");
        } catch (IllegalArgumentException exception) {
            sendJson(exchange, 400, "{\"error\":" + quote(exception.getMessage()) + "}");
        }
    }

    private void staticFiles(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        if (path.contains("..")) {
            sendText(exchange, 400, "Invalid path", "text/plain; charset=utf-8");
            return;
        }
        String resource = "/web" + path;
        try (var input = SmartRouteServer.class.getResourceAsStream(resource)) {
            if (input == null) {
                sendText(exchange, 404, "Not found", "text/plain; charset=utf-8");
                return;
            }
            byte[] bytes = input.readAllBytes();
            String type = path.endsWith(".css") ? "text/css; charset=utf-8"
                    : path.endsWith(".js") ? "application/javascript; charset=utf-8"
                    : "text/html; charset=utf-8";
            exchange.getResponseHeaders().set("Content-Type", type);
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }
    }

    private static Map<String, String> queryParameters(HttpExchange exchange) {
        return java.util.Arrays.stream(exchange.getRequestURI().getRawQuery() == null
                        ? new String[0] : exchange.getRequestURI().getRawQuery().split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(pair -> decode(pair[0]),
                        pair -> pair.length > 1 ? decode(pair[1]) : "",
                        (first, second) -> second));
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String quote(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (char character : value.toCharArray()) {
            switch (character) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> {
                    if (character < 0x20) result.append(String.format("\\u%04x", (int) character));
                    else result.append(character);
                }
            }
        }
        return result.append('"').toString();
    }

    private static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        sendText(exchange, status, body, "application/json; charset=utf-8");
    }

    private static void sendText(HttpExchange exchange, int status, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
