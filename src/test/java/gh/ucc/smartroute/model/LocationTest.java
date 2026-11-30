package gh.ucc.smartroute.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocationTest {
    @Test
    void acceptsValidCapeCoastCoordinates() {
        Location location = new Location("library", "Main Library", 5.1165, -1.2909);
        assertEquals("library", location.id());
        assertEquals(5.1165, location.latitude());
        assertEquals(-1.2909, location.longitude());
    }

    @Test
    void rejectsLatitudeOutsideValidRange() {
        assertThrows(IllegalArgumentException.class,
                () -> new Location("bad", "Bad Place", 91, -1));
    }

    @Test
    void rejectsLongitudeOutsideValidRange() {
        assertThrows(IllegalArgumentException.class,
                () -> new Location("bad", "Bad Place", 5, -181));
    }

    @Test
    void rejectsNonFiniteCoordinates() {
        assertThrows(IllegalArgumentException.class,
                () -> new Location("bad", "Bad Place", Double.NaN, -1));
    }

    @Test
    void locationsWithSameIdAreEqual() {
        Location first = new Location("library", "Main Library", 5.1, -1.2);
        Location second = new Location("library", "Library Entrance", 5.2, -1.3);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }
}
