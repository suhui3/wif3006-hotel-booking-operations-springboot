package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * One booking in the arrivals or departures list.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FrontDeskRowDTO {

    private BookingDTO booking;

    // Empty before check-in
    private List<String> roomNumbers;

    // The guest is still checked in after the check-out date
    private boolean overdue;

}
