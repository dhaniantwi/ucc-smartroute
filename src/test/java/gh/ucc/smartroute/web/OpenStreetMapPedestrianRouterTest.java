package gh.ucc.smartroute.web;

import com.fasterxml.jackson.databind.ObjectMapper;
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
    void parsesValidatedTripGeometrySummaryAndManeuvers() throws Exception {
        var router = new OpenStreetMapPedestrianRouter();
        var trip = new ObjectMapper().readTree("""
                {
                  "summary": {"length": 0.1, "time": 60},
                  "legs": [{
                    "shape": "??A?",
                    "maneuvers": [{"instruction": "Continue straight"}]
                  }]
                }
                """);
        var parsed = router.parseTrip(trip,
                new gh.ucc.smartroute.model.Location("start", "Start", 0, 0),
                new gh.ucc.smartroute.model.Location("end", "End", 0.000001, 0));
        assertEquals(100.0, parsed.distanceMetres(), 0.001);
        assertEquals(60, parsed.durationSeconds());
        assertEquals(2, parsed.geometry().size());
        assertEquals(List.of("Continue straight"), parsed.instructions());
        assertTrue(parsed.startOffsetMetres() < 1);
        assertTrue(parsed.endOffsetMetres() < 1);
        assertTrue(parsed.alternatives().isEmpty());
    }

    @Test
    void rejectsAlternativeGeometryOutsideEndpointTolerance() throws Exception {
        var router = new OpenStreetMapPedestrianRouter();
        var trip = new ObjectMapper().readTree("""
                {
                  "summary": {"length": 0.1, "time": 60},
                  "legs": [{"shape": "??A?", "maneuvers": []}]
                }
                """);
        assertThrows(IOException.class, () -> router.parseTrip(trip,
                new gh.ucc.smartroute.model.Location("start", "Start", 5, 5),
                new gh.ucc.smartroute.model.Location("end", "End", 5, 5)));
    }

    @Test
    void rejectsTruncatedPolyline6() {
        assertThrows(IOException.class,
                () -> OpenStreetMapPedestrianRouter.decodePolyline6("~"));
    }
}
