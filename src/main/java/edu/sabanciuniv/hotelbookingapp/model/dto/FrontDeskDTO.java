package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * The arrivals and departures of one hotel on one date.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FrontDeskDTO {

    private LocalDate date;

    private List<FrontDeskRowDTO> arrivals;

    private List<FrontDeskRowDTO> departures;

}
