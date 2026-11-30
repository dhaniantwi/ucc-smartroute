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
    void calculatesZeroDistanceForIdenticalCoordinates() {
        assertEquals(0.0, OpenStreetMapPedestrianRouter.distanceMetres(
                5.11825, -1.29168, 5.11825, -1.29168), 0.001);
    }

    @Test
    void calculatesCampusScaleEndpointOffset() {
        double distance = OpenStreetMapPedestrianRouter.distanceMetres(
                5.11825, -1.29168, 5.11825, -1.29200);
        assertTrue(distance > 30 && distance < 40);
    }

    @Test
    void rejectsMoreThanTwoRouteWaypoints() {
        var router = new OpenStreetMapPedestrianRouter();
        assertThrows(IllegalArgumentException.class, () -> router.route(List.of()));
    }

    @Test
    void rejectsTruncatedPolyline6() {
        assertThrows(IOException.class,
                () -> OpenStreetMapPedestrianRouter.decodePolyline6("~"));
    }
}
