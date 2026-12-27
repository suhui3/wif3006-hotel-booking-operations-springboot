package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoomStatusRulesTest {

    private final RoomStatusRules rules = new RoomStatusRules();

    @Test
    void outOfOrderComesBeforeEverythingElse() {
        assertEquals(RoomStatus.OUT_OF_ORDER, rules.statusOf(true, false, HousekeepingStatus.DIRTY));
        assertEquals(RoomStatus.OUT_OF_ORDER, rules.statusOf(true, true, HousekeepingStatus.CLEAN));
    }

    @Test
    void occupiedComesBeforeCleanOrDirty() {
        assertEquals(RoomStatus.OCCUPIED, rules.statusOf(false, true, HousekeepingStatus.CLEAN));
        assertEquals(RoomStatus.OCCUPIED, rules.statusOf(false, true, HousekeepingStatus.DIRTY));
    }

    @Test
    void otherRoomsShowTheirSavedStatus() {
        assertEquals(RoomStatus.CLEAN, rules.statusOf(false, false, HousekeepingStatus.CLEAN));
        assertEquals(RoomStatus.DIRTY, rules.statusOf(false, false, HousekeepingStatus.DIRTY));
    }

    @Test
    void countsEveryStatusAlsoWithoutRooms() {
        assertEquals(Map.of(RoomStatus.CLEAN, 2, RoomStatus.DIRTY, 1, RoomStatus.OCCUPIED, 0, RoomStatus.OUT_OF_ORDER, 0),
                rules.countPerStatus(List.of(RoomStatus.CLEAN, RoomStatus.DIRTY, RoomStatus.CLEAN)));
    }

}
