package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * The result of a check-out.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckOutResultDTO {

    private List<String> roomNumbers;

    // Null if the check-in time is unknown
    private Long nightsStayed;

    // Null if the points could not be awarded
    private Long pointsEarned;

}
