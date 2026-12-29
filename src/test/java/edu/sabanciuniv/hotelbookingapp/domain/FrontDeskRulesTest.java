package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrontDeskRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 11);
    private static final Map<RoomType, Integer> TWO_SINGLES_AND_A_DOUBLE = Map.of(RoomType.SINGLE, 2, RoomType.DOUBLE, 1);
    private static final List<RoomUnitDTO> READY = List.of(
            room(1, RoomType.SINGLE), room(2, RoomType.SINGLE), room(3, RoomType.SINGLE),
            room(4, RoomType.DOUBLE), room(5, RoomType.DOUBLE));

    private final FrontDeskRules rules = new FrontDeskRules();

    @Test
    void overdueGuestsAreOnlyInTheListOfToday() {
        LocalDate yesterday = TODAY.minusDays(1);
        LocalDate tomorrow = TODAY.plusDays(1);

        assertTrue(rules.departsOn(TODAY, TODAY, TODAY));
        assertTrue(rules.departsOn(yesterday, TODAY, TODAY));
        assertTrue(rules.departsOn(yesterday, yesterday, TODAY));
        assertFalse(rules.departsOn(yesterday, tomorrow, TODAY));
        assertFalse(rules.departsOn(tomorrow, TODAY, TODAY));
        assertTrue(rules.isOverdue(yesterday, TODAY));
        assertFalse(rules.isOverdue(TODAY, TODAY));
    }

    @Test
    void lateArrivalsAreOnlyInTheListOfTodayUntilTheirStayEnds() {
        LocalDate yesterday = TODAY.minusDays(1);
        LocalDate tomorrow = TODAY.plusDays(1);

        assertTrue(rules.arrivesOn(TODAY, tomorrow, TODAY, TODAY));
        assertTrue(rules.arrivesOn(yesterday, tomorrow, TODAY, TODAY));
        assertTrue(rules.arrivesOn(yesterday, tomorrow, yesterday, TODAY));
        assertFalse(rules.arrivesOn(yesterday, TODAY, TODAY, TODAY));
        assertFalse(rules.arrivesOn(yesterday, TODAY.plusDays(2), tomorrow, TODAY));
        assertFalse(rules.arrivesOn(tomorrow, TODAY.plusDays(2), TODAY, TODAY));
    }

    @Test
    void nightsAreCountedFromTheActualDates() {
        assertEquals(2, rules.nightsStayed(TODAY.minusDays(2), TODAY));
        assertEquals(0, rules.nightsStayed(TODAY, TODAY));
    }

    @Test
    void bookedRoomsAreCountedPerType() {
        assertEquals(TWO_SINGLES_AND_A_DOUBLE, rules.roomsPerType(List.of(
                new RoomSelectionDTO(RoomType.SINGLE, 1), new RoomSelectionDTO(RoomType.DOUBLE, 1),
                new RoomSelectionDTO(RoomType.SINGLE, 1), new RoomSelectionDTO(RoomType.SUITE, 0))));
    }

    @Test
    void shortageNamesTheRoomType() {
        assertNull(rules.findShortage(TWO_SINGLES_AND_A_DOUBLE, READY));
        assertEquals("Not enough Suite rooms are ready: 1 needed, 0 ready", rules.findShortage(Map.of(RoomType.SUITE, 1), READY));
        assertEquals("Not enough Double rooms are ready: 3 needed, 2 ready", error(Map.of(RoomType.DOUBLE, 3), 4L, 5L, 5L));
    }

    @Test
    void acceptsOneDifferentRoomOfTheRightTypeForEveryBookedRoom() {
        assertDoesNotThrow(() -> rules.checkChosenRooms(TWO_SINGLES_AND_A_DOUBLE, READY, List.of(5L, 1L, 3L)));
    }

    @Test
    void rejectsOtherChoices() {
        assertEquals("Choose a room number for every booked room", error(TWO_SINGLES_AND_A_DOUBLE, 1L, 4L));
        assertEquals("Choose a room number for every booked room", error(TWO_SINGLES_AND_A_DOUBLE, 1L, 4L, null));
        assertEquals("Choose a different room number for every booked room", error(TWO_SINGLES_AND_A_DOUBLE, 1L, 1L, 4L));
        assertEquals("A chosen room is no longer available. Choose again.", error(TWO_SINGLES_AND_A_DOUBLE, 1L, 99L, 4L));
        assertEquals("The chosen rooms do not match the booked room types", error(TWO_SINGLES_AND_A_DOUBLE, 1L, 4L, 5L));
        assertThrows(IllegalArgumentException.class, () -> rules.checkChosenRooms(TWO_SINGLES_AND_A_DOUBLE, READY, null));
    }

    private String error(Map<RoomType, Integer> bookedRooms, Long... chosenUnitIds) {
        return assertThrows(IllegalArgumentException.class,
                () -> rules.checkChosenRooms(bookedRooms, READY, Arrays.asList(chosenUnitIds))).getMessage();
    }

    private static RoomUnitDTO room(long id, RoomType roomType) {
        return RoomUnitDTO.builder().id(id).roomType(roomType).build();
    }

}
