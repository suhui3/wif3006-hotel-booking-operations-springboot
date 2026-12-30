package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * A booking as the front desk sees it, with what staff can do with it today.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffBookingDTO {

    private BookingDTO booking;

    // Empty before check-in
    private List<String> roomNumbers;

    private boolean checkInAllowed;

    // Why a confirmed booking cannot be checked in today, or null
    private String checkInProblem;

    // Which room type has too few ready rooms, or null
    private String roomShortage;

    // One per booked room, only if check-in is allowed
    private List<RoomSlotDTO> roomSlots;

    private boolean checkOutAllowed;

    private boolean earlyCheckOut;

    private boolean overdue;

    // Nights since the actual check-in, until the check-out or today. Null if a time is unknown.
    private Long nightsStayed;

    // Null before check-in, and for a booking that was cancelled or not used
    private BillDTO bill;

    // Why the bill could not be generated, or null. The guest cannot be checked out without a bill.
    private String billProblem;

}
