package edu.sabanciuniv.hotelbookingapp.model.enums;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BookingStatusTest {

    @Test
    void onlyCancelledAndNoShowReleaseTheRooms() {
        assertEquals(List.of(CONFIRMED, CHECKED_IN, CHECKED_OUT),
                Arrays.stream(values()).filter(BookingStatus::holdsRooms).toList());
    }

    @Test
    void onlyTheAgreedChangesAreAllowed() {
        assertEquals(List.of(CHECKED_IN, CANCELLED, NO_SHOW), allowedFrom(CONFIRMED));
        assertEquals(List.of(CHECKED_OUT), allowedFrom(CHECKED_IN));
        assertEquals(List.of(), allowedFrom(CHECKED_OUT));
        assertEquals(List.of(), allowedFrom(CANCELLED));
        assertEquals(List.of(), allowedFrom(NO_SHOW));
    }

    private List<BookingStatus> allowedFrom(BookingStatus status) {
        return Arrays.stream(values()).filter(status::canChangeTo).toList();
    }

}
