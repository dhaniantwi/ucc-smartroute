package gh.ucc.smartroute.data;

import gh.ucc.smartroute.graph.WeightedGraph;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class RouteGeometryLoader {
    public record Coordinate(double latitude, double longitude) {
        public Coordinate {
            if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                    || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
                throw new IllegalArgumentException("Invalid GPS coordinate");
            }
        }
    }

    private RouteGeometryLoader() {}

    public static String key(String fromId, String toId) {
        return fromId + "|" + toId;
    }

    public static Map<String, List<Coordinate>> loadFromResources(WeightedGraph graph) throws IOException {
        Map<String, NavigableMap<Integer, Coordinate>> collected = new LinkedHashMap<>();
        try (BufferedReader reader = reader("/data/route_geometry.csv")) {
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                if (header) { header = false; continue; }
                if (line.isBlank()) continue;
                String[] parts = line.split(",", -1);
                if (parts.length != 5) throw new IOException("Invalid route_geometry.csv row: " + line);
                String from = parts[0].trim();
                String to = parts[1].trim();
                try {
                    boolean connected = graph.getNeighbours(from).stream()
                            .anyMatch(edge -> edge.destinationId().equals(to));
                    if (!connected) throw new IllegalArgumentException(
                            "Geometry must belong to an existing graph connection: " + from + " -> " + to);
                    int sequence = Integer.parseInt(parts[2].trim());
                    if (sequence < 1) throw new IllegalArgumentException("Sequence must start at 1");
                    Coordinate coordinate = new Coordinate(
                            Double.parseDouble(parts[3].trim()),
                            Double.parseDouble(parts[4].trim()));
                    String key = key(from, to);
                    NavigableMap<Integer, Coordinate> points =
                            collected.computeIfAbsent(key, ignored -> new TreeMap<>());
                    if (points.putIfAbsent(sequence, coordinate) != null) {
                        throw new IllegalArgumentException("Duplicate point sequence " + sequence
                                + " for " + from + " -> " + to);
                    }
                } catch (RuntimeException exception) {
                    throw new IOException("Invalid route geometry row: " + line, exception);
                }
            }
        }

        Map<String, List<Coordinate>> result = new HashMap<>();
        for (Map.Entry<String, NavigableMap<Integer, Coordinate>> entry : collected.entrySet()) {
            String[] ids = entry.getKey().split("\\|", -1);
            int expectedSequence = 1;
            for (int sequence : entry.getValue().keySet()) {
                if (sequence != expectedSequence++) {
                    throw new IOException("Route geometry sequence must start at 1 and contain no gaps: " + entry.getKey());
                }
            }
            List<Coordinate> forward = List.copyOf(entry.getValue().values());
            result.put(key(ids[0], ids[1]), forward);
            List<Coordinate> reverse = new ArrayList<>(forward);
            Collections.reverse(reverse);
            result.put(key(ids[1], ids[0]), List.copyOf(reverse));
        }
        return Map.copyOf(result);
    }

    private static BufferedReader reader(String resource) throws IOException {
        InputStream stream = RouteGeometryLoader.class.getResourceAsStream(resource);
        if (stream == null) throw new IOException("Missing resource: " + resource);
        return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }
}