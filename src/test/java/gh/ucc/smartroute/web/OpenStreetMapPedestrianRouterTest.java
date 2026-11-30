package gh.ucc.smartroute.web;

import gh.ucc.smartroute.data.RouteGeometryLoader;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OpenStreetMapPedestrianRouterTest {
    @Test
    void decodesZeroCoordinateFromPolyline6() throws Exception {
        assertEquals(List.of(new RouteGeometryLoader.Coordinate(0, 0)),
                OpenStreetMapPedestrianRouter.decodePolyline6("??"));
    }

    @Test
    void decodesSmallPositiveLatitudeDeltaFromPolyline6() throws Exception {
        assertEquals(List.of(new RouteGeometryLoader.Coordinate(0.000001, 0)),
                OpenStreetMapPedestrianRouter.decodePolyline6("A?"));
    }

    @Test
    void rejectsTruncatedPolyline6() {
        assertThrows(IOException.class,
                () -> OpenStreetMapPedestrianRouter.decodePolyline6("~"));
    }
}
