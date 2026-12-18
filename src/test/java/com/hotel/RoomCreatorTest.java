package com.hotel;

import com.hotel.domain.Room;
import com.hotel.factory.DeluxeRoomCreator;
import com.hotel.factory.RoomCreator;
import com.hotel.factory.StandardRoomCreator;
import com.hotel.factory.SuiteRoomCreator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pattern: Factory Method. */
class RoomCreatorTest {

    @Test
    void eachCreatorProducesItsOwnRoomType() {
        Room standard = new StandardRoomCreator().createRoom(101);
        Room deluxe = new DeluxeRoomCreator().createRoom(201);
        Room suite = new SuiteRoomCreator().createRoom(301);

        assertEquals("STANDARD", standard.getType().name());
        assertEquals("DELUXE", deluxe.getType().name());
        assertEquals("SUITE", suite.getType().name());
        assertEquals(101, standard.getNumber());
    }

    @Test
    void callersWorkWithTheAbstractCreatorOnly() {
        RoomCreator standard = new StandardRoomCreator();
        RoomCreator suite = new SuiteRoomCreator();

        assertTrue(suite.createRoom(1).getType().basePrice()
                .compareTo(standard.createRoom(1).getType().basePrice()) > 0);
        assertTrue(suite.createRoom(1).getType().capacity() > standard.createRoom(1).getType().capacity());
    }

    @Test
    void commonValidationLivesInTheCreator() {
        assertThrows(IllegalArgumentException.class, () -> new StandardRoomCreator().createRoom(0));
    }
}
