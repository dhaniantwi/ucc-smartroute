package gh.ucc.smartroute.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CampusDataLoaderTest {
    @Test
    void loadsAllCampusAndNeighbourhoodLocationsInConnectedDemonstrationNetwork() throws Exception {
        var graph = CampusDataLoader.loadFromResources();

        assertEquals(52, graph.size());
        assertEquals(52, graph.breadthFirstSearch("llt").size());
        assertTrue(graph.shortestPath("llt", "new-exam-centre").isPresent());
        assertTrue(graph.shortestPath("sam-jonah-library", "old-library-parking").isPresent());
        assertTrue(graph.shortestPath("hostel-white", "sam-jonah-library").isPresent());
        assertTrue(graph.shortestPath("hostel-florence", "old-library-parking").isPresent());
    }
}
