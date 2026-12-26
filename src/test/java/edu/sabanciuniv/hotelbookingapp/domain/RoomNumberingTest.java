package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoomNumberingTest {

    private final RoomNumbering numbering = new RoomNumbering();

    @Test
    void numbersStartAtRankTimesHundredPlusOne() {
        assertEquals(List.of("101", "102", "103"), numbering.nextNumbers(RoomType.SINGLE, 3, Set.of()));
        assertEquals(List.of("401"), numbering.nextNumbers(RoomType.SUITE, 1, Set.of()));
        assertEquals(List.of(), numbering.nextNumbers(RoomType.DELUXE, 0, Set.of()));
    }

    @Test
    void usedNumbersAreSkipped() {
        assertEquals(List.of("202", "204"), numbering.nextNumbers(RoomType.DOUBLE, 2, Set.of("201", "203")));
    }

    @Test
    void numbersNeverCollideWhenATypeHasMoreThanAHundredRooms() {
        Set<String> used = new HashSet<>();
        for (RoomType type : RoomType.values()) {
            used.addAll(numbering.nextNumbers(type, 250, used));
        }
        assertEquals(1000, used.size());
    }

    @Test
    void typedNumbersAreCleanedUpAndChecked() {
        assertEquals("12A", numbering.normalise(" 12a "));
        assertThrows(IllegalArgumentException.class, () -> numbering.normalise("  "));
        assertThrows(IllegalArgumentException.class, () -> numbering.normalise("1/2"));
        assertThrows(IllegalArgumentException.class, () -> numbering.normalise("12345678901"));
    }

}
