package gh.ucc.smartroute.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import gh.ucc.smartroute.data.RouteGeometryLoader;
import gh.ucc.smartroute.model.Location;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Requests a direct pedestrian route between two selected locations using
 * OpenStreetMap data. It rejects routes whose snapped geometry is too far
 * from either selected point instead of drawing a misleading route.
 */
public final class OpenStreetMapPedestrianRouter {
    private static final URI ROUTE_ENDPOINT =
            URI.create("https://valhalla1.openstreetmap.de/route");
    private static final double MAX_ENDPOINT_OFFSET_METRES = 60.0;
    private static final int SEARCH_RADIUS_METRES = 35;

    private final HttpClient http;
    private final ObjectMapper mapper;

    public OpenStreetMapPedestrianRouter() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build(),
                new ObjectMapper());
    }

    OpenStreetMapPedestrianRouter(HttpClient http, ObjectMapper mapper) {
        this.http = http;
        this.mapper = mapper;
    }

    public PedestrianRoute route(List<Location> waypoints) throws IOException, InterruptedException {
        if (waypoints == null || waypoints.size() != 2) {
            throw new IllegalArgumentException("A pedestrian route requires exactly a start and destination.");
        }

        ObjectNode payload = mapper.createObjectNode();
        ArrayNode locations = payload.putArray("locations");
        for (int i = 0; i < waypoints.size(); i++) {
            Location point = waypoints.get(i);
            ObjectNode location = locations.addObject();
            location.put("lat", point.latitude());
            location.put("lon", point.longitude());
            location.put("name", point.name());
            location.put("type", "break");
            // Valhalla's radius limits candidate-edge search. street_radius is
            // only for matching a supplied street name; it does not limit snapping.
            location.put("radius", SEARCH_RADIUS_METRES);
        }
        payload.put("alternates", 2);
        payload.put("costing", "pedestrian");
        payload.put("units", "kilometers");
        payload.put("shape_format", "polyline6");
        payload.put("directions_type", "instructions");
        payload.put("language", "en-US");
        payload.put("id", "ucc-smartroute-group28");

        HttpRequest request = HttpRequest.newBuilder(ROUTE_ENDPOINT)
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("X-Client-Id", "ucc-smartroute-group28")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload)))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode root;
        try {
            root = mapper.readTree(response.body());
        } catch (Exception exception) {
            throw new IOException("The pedestrian routing service returned an unreadable response.", exception);
        }

        if (response.statusCode() != 200) {
            String detail = root.path("error").asText(
                    root.path("status_message").asText("HTTP " + response.statusCode()));
            throw new IOException("OpenStreetMap pedestrian routing could not find a route: " + detail);
        }

        Location startPoint = waypoints.get(0);
        Location endPoint = waypoints.get(1);
        PedestrianRoute primary = parseTrip(root.path("trip"), startPoint, endPoint);
        List<AlternativeRoute> alternatives = new ArrayList<>();
        JsonNode alternateTrips = root.path("alternates");
        if (alternateTrips.isArray()) {
            for (JsonNode alternate : alternateTrips) {
                try {
                    JsonNode alternateTrip = alternate.has("trip") ? alternate.path("trip") : alternate;
                    PedestrianRoute parsed = parseTrip(alternateTrip, startPoint, endPoint);
                    if (!parsed.geometry().equals(primary.geometry())) alternatives.add(new AlternativeRoute(parsed.geometry(), parsed.distanceMetres(),
                            parsed.durationSeconds(), parsed.instructions(),
                            parsed.startOffsetMetres(), parsed.endOffsetMetres()));
                } catch (IOException ignored) {
                    // An alternative is optional. Never discard a valid primary route
                    // because an alternate is malformed or fails the endpoint check.
                }
            }
        }
        return new PedestrianRoute(primary.geometry(), primary.distanceMetres(),
                primary.durationSeconds(), primary.instructions(),
                primary.startOffsetMetres(), primary.endOffsetMetres(), alternatives);
    }

    private PedestrianRoute parseTrip(JsonNode trip, Location startPoint, Location endPoint) throws IOException {
        JsonNode legs = trip.path("legs");
        if (!legs.isArray() || legs.isEmpty()) {
            throw new IOException("OpenStreetMap did not return a pedestrian route for these points.");
        }

        List<RouteGeometryLoader.Coordinate> geometry = new ArrayList<>();
        List<String> instructions = new ArrayList<>();
        for (JsonNode leg : legs) {
            String encodedShape = leg.path("shape").asText("");
            if (encodedShape.isBlank()) {
                throw new IOException("The pedestrian route did not include map geometry.");
            }
            List<RouteGeometryLoader.Coordinate> legPoints = decodePolyline6(encodedShape);
            int start = !geometry.isEmpty() && !legPoints.isEmpty()
                    && geometry.get(geometry.size() - 1).equals(legPoints.get(0)) ? 1 : 0;
            geometry.addAll(legPoints.subList(start, legPoints.size()));

            JsonNode maneuvers = leg.path("maneuvers");
            if (maneuvers.isArray()) {
                for (JsonNode maneuver : maneuvers) {
                    String instruction = maneuver.path("instruction").asText("").trim();
                    if (!instruction.isBlank()) instructions.add(instruction);
                }
            }
        }

        double kilometres = trip.path("summary").path("length").asDouble(-1);
        int durationSeconds = trip.path("summary").path("time").asInt(0);
        if (geometry.size() < 2 || !Double.isFinite(kilometres) || kilometres <= 0) {
            throw new IOException("The pedestrian routing service returned incomplete route data.");
        }

        RouteGeometryLoader.Coordinate first = geometry.get(0);
        RouteGeometryLoader.Coordinate last = geometry.get(geometry.size() - 1);
        double startOffset = distanceMetres(startPoint.latitude(), startPoint.longitude(),
                first.latitude(), first.longitude());
        double endOffset = distanceMetres(endPoint.latitude(), endPoint.longitude(),
                last.latitude(), last.longitude());

        if (startOffset > MAX_ENDPOINT_OFFSET_METRES || endOffset > MAX_ENDPOINT_OFFSET_METRES) {
            throw new IOException(String.format(
                    java.util.Locale.ROOT,
                    "The mapped walking path is too far from the selected location(s) "
                            + "(start %.0f m, destination %.0f m). The campus coordinates need verification; "
                            + "no route has been drawn.",
                    startOffset, endOffset));
        }

        return new PedestrianRoute(geometry, kilometres * 1000.0,
                durationSeconds, instructions, startOffset, endOffset, List.of());
    }

    static double distanceMetres(double lat1, double lon1, double lat2, double lon2) {
        double radius = 6_371_000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * radius * Math.asin(Math.sqrt(a));
    }

    static List<RouteGeometryLoader.Coordinate> decodePolyline6(String encoded) throws IOException {
        List<RouteGeometryLoader.Coordinate> points = new ArrayList<>();
        int index = 0;
        long latitude = 0;
        long longitude = 0;

        while (index < encoded.length()) {
            long[] latResult = decodeValue(encoded, index);
            index = (int) latResult[1];
            long[] lonResult = decodeValue(encoded, index);
            index = (int) lonResult[1];
            latitude += latResult[0];
            longitude += lonResult[0];
            points.add(new RouteGeometryLoader.Coordinate(
                    latitude / 1_000_000.0, longitude / 1_000_000.0));
        }
        return List.copyOf(points);
    }

    private static long[] decodeValue(String encoded, int start) throws IOException {
        long result = 0;
        int shift = 0;
        int index = start;
        boolean complete = false;
        while (index < encoded.length()) {
            int value = encoded.charAt(index++) - 63;
            if (value < 0 || value > 63 || shift > 60) {
                throw new IOException("Invalid encoded pedestrian route geometry.");
            }
            result |= (long) (value & 0x1f) << shift;
            if (value < 0x20) {
                complete = true;
                break;
            }
            shift += 5;
        }
        if (!complete) throw new IOException("Truncated encoded pedestrian route geometry.");
        long delta = (result & 1) != 0 ? ~(result >> 1) : (result >> 1);
        return new long[]{delta, index};
    }

    public record PedestrianRoute(
            List<RouteGeometryLoader.Coordinate> geometry,
            double distanceMetres,
            int durationSeconds,
            List<String> instructions,
            double startOffsetMetres,
            double endOffsetMetres,
            List<AlternativeRoute> alternatives) {
        public PedestrianRoute {
            geometry = List.copyOf(geometry);
            instructions = List.copyOf(instructions);
            alternatives = List.copyOf(alternatives);
        }
    }

    public record AlternativeRoute(
            List<RouteGeometryLoader.Coordinate> geometry,
            double distanceMetres,
            int durationSeconds,
            List<String> instructions,
            double startOffsetMetres,
            double endOffsetMetres) {
        public AlternativeRoute {
            geometry = List.copyOf(geometry);
            instructions = List.copyOf(instructions);
        }
    }
}
