package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookedNightsCounterTest {

    private static final LocalDate MON = LocalDate.of(2027, 1, 11);

    private final BookedNightsCounter counter = new BookedNightsCounter();

    @Test
    void checkoutNightIsNotCountedAndSharedNightsAreAddedUp() {
        List<BookingSummaryDTO> bookings = List.of(
                booking(MON, MON.plusDays(2), 2),
                booking(MON.plusDays(1), MON.plusDays(3), 1));

        assertEquals(Map.of(MON, 2, MON.plusDays(1), 3, MON.plusDays(2), 1, MON.plusDays(3), 0),
                counter.count(bookings, MON, MON.plusDays(4)));
    }

    @Test
    void nightsOutsideTheRangeAreIgnored() {
        assertEquals(Map.of(MON, 2, MON.plusDays(1), 2),
                counter.count(List.of(booking(MON.minusDays(5), MON.plusDays(5), 2)), MON, MON.plusDays(2)));
    }

    @Test
    void rangeMustNotEndBeforeItStarts() {
        assertThrows(IllegalArgumentException.class, () -> counter.count(List.of(), MON, MON.minusDays(1)));
    }

    private BookingSummaryDTO booking(LocalDate checkin, LocalDate checkout, int rooms) {
        return BookingSummaryDTO.builder().checkinDate(checkin).checkoutDate(checkout).roomCount(rooms).build();
    }

}
