package gh.ucc.smartroute.demo;

import gh.ucc.smartroute.graph.WeightedGraph;
import gh.ucc.smartroute.model.Location;

import java.util.stream.Collectors;

/**
 * Builds a small illustrative graph so the algorithms can be demonstrated
 * without inventing pedestrian connections in the live UCC campus dataset.
 */
public final class AlgorithmDemo {
    private AlgorithmDemo() {}

    public static String createReport() {
        WeightedGraph example = new WeightedGraph();
        example.addLocation(new Location("gate", "Example Gate", 0, 0));
        example.addLocation(new Location("library", "Example Library", 0, 0));
        example.addLocation(new Location("lecture", "Example Lecture Block", 0, 0));
        example.addLocation(new Location("centre", "Example Student Centre", 0, 0));

        // Neighbour insertion order makes the BFS and DFS traversal orders visibly different.
        example.addConnection("gate", "lecture", 300);
        example.addConnection("gate", "library", 120);
        example.addConnection("lecture", "centre", 80);
        example.addConnection("library", "lecture", 100);
        example.addConnection("library", "centre", 350);

        var route = example.shortestPath("gate", "centre").orElseThrow();
        String shortestPath = route.locations().stream()
                .map(Location::name)
                .collect(Collectors.joining(" -> "));
        String bfs = example.breadthFirstSearch("gate").stream()
                .map(Location::name)
                .collect(Collectors.joining(" -> "));
        String dfs = example.depthFirstSearch("gate").stream()
                .map(Location::name)
                .collect(Collectors.joining(" -> "));

        return """
                ALGORITHM DEMONSTRATION — ILLUSTRATIVE DATA ONLY
                This separate sample graph is not a verified UCC pedestrian map.

                Dijkstra shortest path:
                %s
                Total sample weight: %.0f m

                Breadth-First Search (BFS):
                %s

                Depth-First Search (DFS):
                %s

                The live campus map remains unchanged. Add real campus edges only after
                the walking paths and measured distances have been verified.
                """.formatted(shortestPath, route.totalDistanceMetres(), bfs, dfs);
    }
}