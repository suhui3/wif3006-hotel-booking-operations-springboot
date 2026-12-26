package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * The rooms of one type held by one booking.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingSummaryDTO {

    private Long bookingId;

    private String confirmationNumber;

    private String customerName;

    private LocalDate checkinDate;

    private LocalDate checkoutDate;

    private BookingStatus status;

    private int roomCount;

}
