package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Counts booked rooms for each night. Plain Java, so the same class can be used in the OSGi version.
 */
public class BookedNightsCounter {

    /**
     * Rooms booked on each night from "from" up to, but not including, "to". A night without bookings has 0.
     * A booking counts on every night from check-in up to, but not including, check-out.
     */
    public Map<LocalDate, Integer> count(List<BookingSummaryDTO> bookings, LocalDate from, LocalDate to) {
        Map<LocalDate, Integer> bookedRooms = new TreeMap<>();
        from.datesUntil(to).forEach(night -> bookedRooms.put(night, 0));

        for (BookingSummaryDTO booking : bookings) {
            booking.getCheckinDate().datesUntil(booking.getCheckoutDate())
                    .forEach(night -> bookedRooms.computeIfPresent(night, (date, rooms) -> rooms + booking.getRoomCount()));
        }
        return bookedRooms;
    }

}
