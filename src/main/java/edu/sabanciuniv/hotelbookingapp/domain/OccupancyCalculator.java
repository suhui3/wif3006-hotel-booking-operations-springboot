package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyFiguresDTO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The occupancy report formulas. Plain Java, so the same class can be used in the OSGi version.
 * <ul>
 * <li>Occupancy rate = room-nights sold / room-nights available x 100%</li>
 * <li>ADR (average daily rate) = room revenue / room-nights sold</li>
 * <li>RevPAR (revenue per available room) = room revenue / room-nights available</li>
 * </ul>
 */
public class OccupancyCalculator {

    /**
     * A rate that would divide by 0 is null.
     */
    public OccupancyFiguresDTO calculate(long roomNightsAvailable, long roomNightsSold, BigDecimal roomRevenue) {
        return OccupancyFiguresDTO.builder()
                .roomNightsAvailable(roomNightsAvailable)
                .roomNightsSold(roomNightsSold)
                .roomRevenue(roomRevenue.setScale(2, RoundingMode.HALF_UP))
                .occupancyPercent(divide(BigDecimal.valueOf(roomNightsSold * 100), roomNightsAvailable, 1))
                .averageDailyRate(divide(roomRevenue, roomNightsSold, 2))
                .revenuePerAvailableRoom(divide(roomRevenue, roomNightsAvailable, 2))
                .build();
    }

    /**
     * The hotel's figures. The rates are calculated again from the sums, because an average of the room types' rates
     * would be wrong when the types have different numbers of rooms.
     */
    public OccupancyFiguresDTO total(List<OccupancyFiguresDTO> figures) {
        return calculate(
                figures.stream().mapToLong(OccupancyFiguresDTO::getRoomNightsAvailable).sum(),
                figures.stream().mapToLong(OccupancyFiguresDTO::getRoomNightsSold).sum(),
                figures.stream().map(OccupancyFiguresDTO::getRoomRevenue).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private BigDecimal divide(BigDecimal amount, long divisor, int decimals) {
        return divisor == 0 ? null : amount.divide(BigDecimal.valueOf(divisor), decimals, RoundingMode.HALF_UP);
    }

}
