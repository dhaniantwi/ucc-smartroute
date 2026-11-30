package gh.ucc.smartroute.demo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AlgorithmDemoTest {
    @Test
    void reportDemonstratesAllThreeGraphAlgorithmsWithoutClaimingRealCampusRoutes() {
        String report = AlgorithmDemo.createReport();

        assertTrue(report.contains("Dijkstra shortest path:"));
        assertTrue(report.contains("Example Gate -> Example Library -> Example Lecture Block -> Example Student Centre"));
        assertTrue(report.contains("Total sample weight: 300 m"));
        assertTrue(report.contains("Breadth-First Search (BFS):"));
        assertTrue(report.contains("Example Gate -> Example Lecture Block -> Example Library -> Example Student Centre"));
        assertTrue(report.contains("Depth-First Search (DFS):"));
        assertTrue(report.contains("Example Gate -> Example Lecture Block -> Example Student Centre -> Example Library"));
        assertTrue(report.contains("ILLUSTRATIVE DATA ONLY"));
        assertTrue(report.contains("not a verified UCC pedestrian map"));
    }
}