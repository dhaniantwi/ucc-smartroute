package gh.ucc.smartroute.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CampusDataLoaderTest {
    @Test
    void loadsFortyDemoLocationsAndConnectedDemonstrationNetwork() throws Exception {
        var graph = CampusDataLoader.loadFromResources();

        assertEquals(40, graph.size());
        assertEquals(40, graph.breadthFirstSearch("llt").size());
        assertTrue(graph.shortestPath("llt", "new-exam-centre").isPresent());
        assertTrue(graph.shortestPath("sam-jonah-library", "old-library-parking").isPresent());
    }
}
