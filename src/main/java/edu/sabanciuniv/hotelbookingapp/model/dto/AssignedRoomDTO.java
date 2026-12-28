package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A numbered room given to a booking.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignedRoomDTO {

    private Long bookingId;

    private Long unitId;

    private String roomNumber;

}
