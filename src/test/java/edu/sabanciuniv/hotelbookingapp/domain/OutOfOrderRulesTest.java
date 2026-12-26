package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OutOfOrderRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 11);

    private final OutOfOrderRules rules = new OutOfOrderRules();

    @Test
    void acceptsABlockThatStartsToday() {
        assertDoesNotThrow(() -> check(0, 1, "Water leak"));
    }

    @Test
    void rejectsInvalidDates() {
        assertEquals("The out-of-order date cannot be in the past", error(-1, 2, "Water leak"));
        assertEquals("The back-in-service date must be after the out-of-order date", error(3, 3, "Water leak"));
        assertEquals("The back-in-service date must be after the out-of-order date", error(3, 2, "Water leak"));
        assertEquals("Enter both dates", assertThrows(IllegalArgumentException.class,
                () -> rules.checkNewBlock(TODAY, null, "Water leak", TODAY, List.of())).getMessage());
    }

    @Test
    void rejectsAMissingOrLongReason() {
        assertEquals("Enter a reason", error(0, 1, "  "));
        assertEquals("Enter a reason", error(0, 1, null));
        assertEquals("Use at most 200 characters for the reason", error(0, 1, "x".repeat(201)));
        assertDoesNotThrow(() -> check(0, 1, "x".repeat(200)));
    }

    @Test
    void rejectsAnOverlapButAcceptsBlocksNextToEachOther() {
        OutOfOrderBlockDTO existing = block(5, 8);

        assertDoesNotThrow(() -> check(3, 5, "Paint", existing));
        assertDoesNotThrow(() -> check(8, 9, "Paint", existing));
        assertEquals("Room 101 is already out of order from 2027-01-16 until 2027-01-19", error(7, 9, "Paint", existing));
        for (int[] days : new int[][]{{3, 6}, {6, 7}, {4, 9}, {5, 8}}) {
            assertThrows(IllegalArgumentException.class, () -> check(days[0], days[1], "Paint", existing));
        }
    }

    @Test
    void countsBlockedRoomsOnEachNightOfTheRange() {
        List<OutOfOrderBlockDTO> blocks = List.of(block(-5, 2), block(1, 3), block(9, 10));

        // The second room is back in service on day 3, so that night is not counted
        assertEquals(Map.of(day(0), 1, day(1), 2, day(2), 1), rules.outOfOrderPerNight(blocks, day(0), day(5)));
    }

    @Test
    void findsBookingsThatStayOnTheNights() {
        BookingSummaryDTO first = booking(0, 2);
        BookingSummaryDTO second = booking(2, 4);

        assertEquals(List.of(second), rules.bookingsOnNights(List.of(first, second), List.of(day(2))));
        assertEquals(List.of(first, second), rules.bookingsOnNights(List.of(first, second), List.of(day(1), day(3))));
        assertEquals(List.of(), rules.bookingsOnNights(List.of(first, second), List.of(day(4))));
    }

    private static LocalDate day(int days) {
        return TODAY.plusDays(days);
    }

    private void check(int from, int to, String reason, OutOfOrderBlockDTO... blocks) {
        rules.checkNewBlock(day(from), day(to), reason, TODAY, List.of(blocks));
    }

    private String error(int from, int to, String reason, OutOfOrderBlockDTO... blocks) {
        return assertThrows(IllegalArgumentException.class, () -> check(from, to, reason, blocks)).getMessage();
    }

    private OutOfOrderBlockDTO block(int from, int to) {
        return OutOfOrderBlockDTO.builder().roomNumber("101").startDate(day(from)).endDate(day(to)).build();
    }

    private BookingSummaryDTO booking(int from, int to) {
        return BookingSummaryDTO.builder().checkinDate(day(from)).checkoutDate(day(to)).build();
    }

}
