package edu.sabanciuniv.hotelbookingapp.exception;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import lombok.Getter;

import java.util.List;

/**
 * Thrown when a room cannot be put out of order, because the hotel needs it for bookings.
 */
@Getter
public class RoomNeededForBookingsException extends RuntimeException {

    private final List<BookingSummaryDTO> affectedBookings;

    public RoomNeededForBookingsException(String message, List<BookingSummaryDTO> affectedBookings) {
        super(message);
        this.affectedBookings = affectedBookings;
    }

}
