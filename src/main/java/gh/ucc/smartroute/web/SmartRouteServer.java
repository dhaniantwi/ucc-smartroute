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
    private final OpenStreetMapPedestrianRouter pedestrianRouter = new OpenStreetMapPedestrianRouter();

    private SmartRouteServer() throws IOException {
        graph = CampusDataLoader.loadFromResources();
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        SmartRouteServer application = new SmartRouteServer();
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/health", exchange -> sendJson(exchange, 200, "{\"status\":\"ok\",\"service\":\"UCC SmartRoute\"}"));
        server.createContext("/api/locations", application::locations);
        server.createContext("/api/map-config", application::mapConfig);
        server.createContext("/api/offline-package", application::offlinePackage);
        server.createContext("/api/nearby", application::nearby);
        server.createContext("/api/shortest-path", application::shortestPath);
        server.createContext("/api/route", application::route);
        server.createContext("/api/traversal", application::traversal);
        server.createContext("/api/demo", exchange -> sendJson(exchange, 200, "{\"report\":" + quote(AlgorithmDemo.createReport()) + "}"));
        server.createContext("/", application::staticFiles);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        System.out.println("UCC SmartRoute web server listening on port " + port);
    }

    /**
     * Exposes only the Mapbox public token required by browser-side raster tiles.
     * The token is intentionally public; secret Mapbox tokens must never be used here.
     */
    private void mapConfig(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"GET required\"}");
            return;
        }
        String publicToken = System.getenv().getOrDefault("MAPBOX_PUBLIC_TOKEN", "");
        if (!publicToken.isBlank() && !publicToken.startsWith("pk.")) {
            publicToken = "";
        }
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        sendJson(exchange, 200, "{" + quote("mapboxPublicToken") + ":" + quote(publicToken) + "}");
    }

    private void locations(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{" + quote("error") + ":" + quote("GET required") + "}");
            return;
        }
        String json = graph.getLocations().stream()
                .map(location -> "{" + quote("id") + ":" + quote(location.id())
                        + "," + quote("name") + ":" + quote(location.name())
                        + "," + quote("latitude") + ":" + location.latitude()
                        + "," + quote("longitude") + ":" + location.longitude()
                        + "," + quote("site") + ":" + quote(locationSite(location.id(), location.latitude()))
                        + "," + quote("type") + ":" + quote(locationType(location.id()))
                        + "," + quote("category") + ":" + quote(locationCategory(location.id(), location.name()))
                        + "," + quote("area") + ":" + quote(locationArea(location.id(), location.latitude())) + "}")
                .collect(Collectors.joining(",", "[", "]"));
        sendJson(exchange, 200, json);
    }

    /**
     * Exports the complete campus directory and weighted graph as one offline package.
     * The graph weights remain explicitly marked as demonstration data.
     */
    private void offlinePackage(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"GET required\"}");
            return;
        }
        String locations = graph.getLocations().stream()
                .map(location -> "{" + quote("id") + ":" + quote(location.id())
                        + "," + quote("name") + ":" + quote(location.name())
                        + "," + quote("latitude") + ":" + location.latitude()
                        + "," + quote("longitude") + ":" + location.longitude()
                        + "," + quote("site") + ":" + quote(locationSite(location.id(), location.latitude()))
                        + "," + quote("type") + ":" + quote(locationType(location.id()))
                        + "," + quote("category") + ":" + quote(locationCategory(location.id(), location.name()))
                        + "," + quote("area") + ":" + quote(locationArea(location.id(), location.latitude())) + "}")
                .collect(Collectors.joining(",", "[", "]"));

        String edges = graph.getLocations().stream()
                .flatMap(location -> graph.getNeighbours(location.id()).stream()
                        .filter(edge -> location.id().compareTo(edge.destinationId()) < 0)
                        .map(edge -> "{" + quote("from") + ":" + quote(location.id())
                                + "," + quote("to") + ":" + quote(edge.destinationId())
                                + "," + quote("weightMetres") + ":" + edge.weight() + "}"))
                .collect(Collectors.joining(",", "[", "]"));

        String manifest = "{" + quote("packageId") + ":" + quote("ucc-campus")
                + "," + quote("schemaVersion") + ":1"
                + "," + quote("coverage") + ":" + quote("University of Cape Coast — complete campus and listed nearby places")
                + "," + quote("createdAt") + ":" + quote(java.time.Instant.now().toString())
                + "," + quote("locationCount") + ":" + graph.size()
                + "," + quote("edgeCount") + ":" + graph.getLocations().stream()
                        .mapToInt(location -> (int) graph.getNeighbours(location.id()).stream()
                                .filter(edge -> location.id().compareTo(edge.destinationId()) < 0).count()).sum()
                + "," + quote("graphDataStatus") + ":" + quote("demonstration graph; edge weights require field verification")
                + "}";
        String json = "{" + quote("manifest") + ":" + manifest
                + "," + quote("locations") + ":" + locations
                + "," + quote("edges") + ":" + edges
                + "," + quote("attribution") + ":" + quote("Campus locations and graph data supplied by the UCC SmartRoute project. Map imagery and live pedestrian routing are not included in this data package.")
                + "}";
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        sendJson(exchange, 200, json);
    }

    private static String locationSite(String id, double latitude) {
        if (id.equals("landmark-old-site-shuttle")) return "old";
        if (id.startsWith("hostel-") || id.startsWith("area-") || id.equals("landmark-amamoma-community-centre") || id.equals("landmark-kwaprow-park")) return "nearby";
        return latitude < 5.11 ? "old" : "new";
    }

    private static String locationCategory(String id, String name) {
        String key = (id + " " + name).toLowerCase(java.util.Locale.ROOT);
        if (id.startsWith("hostel-") || key.contains("hall")) return "Accommodation";
        if (key.contains("library")) return "Library";
        if (key.contains("lecture theatre") || key.contains("auditorium") || key.contains("exam centre")) return "Academic";
        if (key.contains("administration") || key.contains("office") || key.contains("mis")) return "Administration";
        if (key.contains("hospital") || key.contains("health")) return "Health";
        if (key.contains("church") || key.contains("mosque")) return "Worship";
        if (key.contains("market") || key.contains("cafe") || key.contains("caf")) return "Food and shopping";
        if (id.startsWith("area-") || key.contains("community")) return "Neighbourhood";
        if (id.startsWith("landmark-") || key.contains("gate") || key.contains("sports") || key.contains("park")) return "Landmark";
        return "Campus facility";
    }

    private static String locationArea(String id, double latitude) {
        if (id.equals("landmark-old-site-shuttle")) return "Old Site / Southern Campus";
        if (id.startsWith("hostel-") || id.startsWith("area-")
                || id.equals("landmark-amamoma-community-centre") || id.equals("landmark-kwaprow-park")) {
            return "Cape Coast / nearby";
        }
        return latitude < 5.11 ? "Old Site / Southern Campus" : "New Site / Northern Campus";
    }

    private void nearby(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{" + quote("error") + ":" + quote("GET required") + "}");
            return;
        }
        Map<String, String> query = queryParameters(exchange);
        try {
            double latitude = Double.parseDouble(query.getOrDefault("lat", ""));
            double longitude = Double.parseDouble(query.getOrDefault("lon", ""));
            if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                    || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
                throw new IllegalArgumentException("GPS coordinates are outside valid ranges.");
            }
            int limit = Math.max(1, Math.min(20, Integer.parseInt(query.getOrDefault("limit", "8"))));
            String items = graph.getLocations().stream()
                    .map(location -> Map.entry(location, distanceMetres(latitude, longitude,
                            location.latitude(), location.longitude())))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(limit)
                    .map(entry -> {
                        Location location = entry.getKey();
                        return "{" + quote("id") + ":" + quote(location.id())
                                + "," + quote("name") + ":" + quote(location.name())
                                + "," + quote("latitude") + ":" + location.latitude()
                                + "," + quote("longitude") + ":" + location.longitude()
                                + "," + quote("category") + ":" + quote(locationCategory(location.id(), location.name()))
                                + "," + quote("area") + ":" + quote(locationArea(location.id(), location.latitude()))
                                + "," + quote("straightLineMetres") + ":" + Math.round(entry.getValue()) + "}";
                    }).collect(Collectors.joining(",", "[", "]"));
            sendJson(exchange, 200, "{" + quote("results") + ":" + items
                    + "," + quote("distanceType") + ":" + quote("straight-line estimate, not a walking route") + "}");
        } catch (NumberFormatException exception) {
            sendJson(exchange, 400, "{" + quote("error") + ":" + quote("Valid lat, lon and optional limit parameters are required.") + "}");
        } catch (IllegalArgumentException exception) {
            sendJson(exchange, 400, "{" + quote("error") + ":" + quote(exception.getMessage()) + "}");
        }
    }

    private void shortestPath(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{" + quote("error") + ":" + quote("GET required") + "}");
            return;
        }
        Map<String, String> query = queryParameters(exchange);
        String from = query.get("from"), to = query.get("to");
        if (from == null || to == null || from.isBlank() || to.isBlank()) {
            sendJson(exchange, 400, "{" + quote("error") + ":" + quote("Both from and to location IDs are required.") + "}");
            return;
        }
        try {
            var route = graph.shortestPath(from, to);
            if (route.isEmpty()) {
                sendJson(exchange, 404, "{" + quote("error") + ":" + quote("No path exists in the current weighted demonstration graph between those locations.") + "}");
                return;
            }
            var result = route.get();
            String locations = result.locations().stream()
                    .map(location -> "{" + quote("id") + ":" + quote(location.id()) + "," + quote("name") + ":" + quote(location.name()) + "}")
                    .collect(Collectors.joining(",", "[", "]"));
            sendJson(exchange, 200, "{" + quote("algorithm") + ":" + quote("Dijkstra")
                    + "," + quote("totalWeightMetres") + ":" + result.totalDistanceMetres()
                    + "," + quote("locations") + ":" + locations
                    + "," + quote("dataStatus") + ":" + quote("demonstration graph; edge weights require field verification") + "}");
        } catch (IllegalArgumentException exception) {
            sendJson(exchange, 400, "{" + quote("error") + ":" + quote(exception.getMessage()) + "}");
        }
    }

    private static double distanceMetres(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1), dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6_371_000.0 * 2 * Math.asin(Math.sqrt(a));
    }

    private static String locationType(String id) {
        if (id.startsWith("hostel-")) return "Student hostel";
        if (id.startsWith("area-")) return "Neighbourhood";
        if (id.startsWith("landmark-")) return "Town landmark";
        return "Campus location";
    }

    private void route(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"GET required\"}");
            return;
        }
        Map<String, String> query = queryParameters(exchange);
        String from = query.get("from"), to = query.get("to");
        if (to == null || to.isBlank()) {
            sendJson(exchange, 400, "{\"error\":\"A destination is required.\"}");
            return;
        }
        try {
            Location destination = graph.getLocation(to);
            boolean gpsStart = query.containsKey("lat") && query.containsKey("lon");
            double latitude = gpsStart ? Double.parseDouble(query.get("lat")) : 0;
            double longitude = gpsStart ? Double.parseDouble(query.get("lon")) : 0;
            Location origin = gpsStart
                    ? new Location("current-gps", "Your current location", latitude, longitude)
                    : graph.getLocation(from);
            if (origin.id().equals(destination.id())) {
                sendJson(exchange, 400, "{\"error\":\"Starting point and destination are the same.\"}");
                return;
            }

            // Real pedestrian navigation uses only the selected start and destination.
            // The illustrative Dijkstra graph is kept separately for the algorithm lab;
            // its unverified edges must never force real-world walking directions.
            List<Location> path = List.of(origin, destination);
            OpenStreetMapPedestrianRouter.PedestrianRoute walkingRoute;
            try {
                walkingRoute = pedestrianRouter.route(path);
            } catch (IOException exception) {
                sendJson(exchange, 422, "{\"error\":" + quote(
                        "No trustworthy mapped pedestrian route was returned. "
                                + "No line has been drawn. " + exception.getMessage()) + "}");
                return;
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                sendJson(exchange, 503, "{\"error\":\"Pedestrian routing was interrupted. Please try again.\"}");
                return;
            }

            String pathJson = path.stream().map(location -> "{\"id\":" + quote(location.id())
                    + ",\"name\":" + quote(location.name()) + ",\"latitude\":" + location.latitude()
                    + ",\"longitude\":" + location.longitude() + "}").collect(Collectors.joining(",", "[", "]"));
            String pointsJson = walkingRoute.geometry().stream()
                    .map(point -> "[" + point.latitude() + "," + point.longitude() + "]")
                    .collect(Collectors.joining(",", "[", "]"));
            String instructionsJson = walkingRoute.instructions().stream()
                    .map(SmartRouteServer::quote).collect(Collectors.joining(",", "[", "]"));
            String alternativesJson = walkingRoute.alternatives().stream().map(alternative -> {
                String geometry = alternative.geometry().stream()
                        .map(point -> "[" + point.latitude() + "," + point.longitude() + "]")
                        .collect(Collectors.joining(",", "[", "]"));
                String maneuvers = alternative.instructions().stream()
                        .map(SmartRouteServer::quote).collect(Collectors.joining(",", "[", "]"));
                return "{" + quote("distanceMetres") + ":" + alternative.distanceMetres()
                        + "," + quote("durationSeconds") + ":" + alternative.durationSeconds()
                        + "," + quote("geometry") + ":" + geometry
                        + "," + quote("maneuvers") + ":" + maneuvers
                        + "," + quote("startOffsetMetres") + ":" + alternative.startOffsetMetres()
                        + "," + quote("endOffsetMetres") + ":" + alternative.endOffsetMetres() + "}";
            }).collect(Collectors.joining(",", "[", "]"));

            sendJson(exchange, 200, "{\"distanceMetres\":" + walkingRoute.distanceMetres()
                    + ",\"durationSeconds\":" + walkingRoute.durationSeconds()
                    + ",\"locations\":" + pathJson + ",\"geometry\":" + pointsJson
                    + ",\"maneuvers\":" + instructionsJson
                    + ",\"alternatives\":" + alternativesJson
                    + ",\"simulated\":false,\"gpsStart\":" + gpsStart
                    + ",\"startOffsetMetres\":" + walkingRoute.startOffsetMetres()
                    + ",\"endOffsetMetres\":" + walkingRoute.endOffsetMetres()
                    + ",\"provider\":\"OpenStreetMap pedestrian network\","
                    + "\"notice\":" + quote("Walking geometry is from OpenStreetMap and is checked against the selected endpoints. Campus coordinates are still demonstration data and must be verified before real-world use.") + "}");
        } catch (IllegalArgumentException exception) {
            sendJson(exchange, 400, "{\"error\":" + quote(exception.getMessage() == null
                    ? "Invalid location or GPS coordinates." : exception.getMessage()) + "}");
        }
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
        String requestMethod = exchange.getRequestMethod();
        if (!"GET".equals(requestMethod) && !"HEAD".equals(requestMethod)) {
            sendText(exchange, 405, "GET or HEAD required", "text/plain; charset=utf-8");
            return;
        }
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
                    : path.endsWith(".webmanifest") ? "application/manifest+json; charset=utf-8"
                    : path.endsWith(".json") ? "application/json; charset=utf-8"
                    : "text/html; charset=utf-8";
            exchange.getResponseHeaders().set("Content-Type", type);
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(200, "HEAD".equals(requestMethod) ? -1 : bytes.length);
            if (!"HEAD".equals(requestMethod)) {
                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(bytes);
                }
            } else {
                exchange.close();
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
