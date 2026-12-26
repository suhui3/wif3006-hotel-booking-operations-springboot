package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * The figures of an occupancy report for a hotel or one room type. A rate that cannot be calculated is null.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OccupancyFiguresDTO {

    private long roomNightsAvailable;

    private long roomNightsSold;

    private BigDecimal roomRevenue;

    // Null if no rooms were available
    private BigDecimal occupancyPercent;

    // Null if no rooms were sold
    private BigDecimal averageDailyRate;

    // Null if no rooms were available
    private BigDecimal revenuePerAvailableRoom;

}
