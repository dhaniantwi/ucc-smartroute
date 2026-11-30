package gh.ucc.smartroute.data;

import gh.ucc.smartroute.graph.WeightedGraph;
import gh.ucc.smartroute.model.Location;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RouteGeometryLoaderTest {
    @Test
    void acceptsValidGpsCoordinates() {
        assertDoesNotThrow(() -> new RouteGeometryLoader.Coordinate(5.12, -1.29));
    }

    @Test
    void rejectsCoordinatesOutsideLatitudeAndLongitudeRanges() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteGeometryLoader.Coordinate(91, -1.29));
        assertThrows(IllegalArgumentException.class,
                () -> new RouteGeometryLoader.Coordinate(5.12, -181));
    }

    @Test
    void emptyGeometryFileLoadsWithoutInventingMapShapes() throws Exception {
        WeightedGraph graph = new WeightedGraph();
        graph.addLocation(new Location("a", "A", 5.1, -1.2));
        graph.addLocation(new Location("b", "B", 5.2, -1.3));
        graph.addConnection("a", "b", 100);

        assertTrue(RouteGeometryLoader.loadFromResources(graph).isEmpty());
    }

    @Test
    void edgeKeyPreservesDirection() {
        assertNotEquals(RouteGeometryLoader.key("a", "b"),
                RouteGeometryLoader.key("b", "a"));
    }
}