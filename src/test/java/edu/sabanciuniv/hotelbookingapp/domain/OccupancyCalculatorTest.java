package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyFiguresDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OccupancyCalculatorTest {

    private final OccupancyCalculator calculator = new OccupancyCalculator();

    @Test
    void calculatesTheThreeRates() {
        OccupancyFiguresDTO figures = calculator.calculate(295, 118, new BigDecimal("17700"));

        assertEquals(new BigDecimal("40.0"), figures.getOccupancyPercent());
        assertEquals(new BigDecimal("150.00"), figures.getAverageDailyRate());
        assertEquals(new BigDecimal("60.00"), figures.getRevenuePerAvailableRoom());
        assertEquals(new BigDecimal("17700.00"), figures.getRoomRevenue());
    }

    @Test
    void nothingSold() {
        OccupancyFiguresDTO figures = calculator.calculate(295, 0, BigDecimal.ZERO);

        assertEquals(new BigDecimal("0.0"), figures.getOccupancyPercent());
        assertNull(figures.getAverageDailyRate());
        assertEquals(new BigDecimal("0.00"), figures.getRevenuePerAvailableRoom());
    }

    @Test
    void nothingAvailable() {
        OccupancyFiguresDTO figures = calculator.calculate(0, 0, BigDecimal.ZERO);

        assertNull(figures.getOccupancyPercent());
        assertNull(figures.getAverageDailyRate());
        assertNull(figures.getRevenuePerAvailableRoom());
    }

    @Test
    void ratesAreRoundedHalfUp() {
        // 2/3 = 66.67%, 100/3 = 33.333, 200.01/2 = 100.005
        assertEquals(new BigDecimal("66.7"), calculator.calculate(3, 2, new BigDecimal("200.01")).getOccupancyPercent());
        assertEquals(new BigDecimal("100.01"), calculator.calculate(3, 2, new BigDecimal("200.01")).getAverageDailyRate());
        assertEquals(new BigDecimal("33.33"), calculator.calculate(3, 3, new BigDecimal("100")).getRevenuePerAvailableRoom());
    }

    @Test
    void hotelRatesComeFromTheSumsNotFromTheAverageOfTheTypes() {
        OccupancyFiguresDTO total = calculator.total(List.of(
                calculator.calculate(90, 9, new BigDecimal("900")),       // 10%
                calculator.calculate(10, 10, new BigDecimal("5000"))));   // 100%

        assertEquals(100, total.getRoomNightsAvailable());
        assertEquals(19, total.getRoomNightsSold());
        assertEquals(new BigDecimal("19.0"), total.getOccupancyPercent());
        assertEquals(new BigDecimal("310.53"), total.getAverageDailyRate());
        assertEquals(new BigDecimal("59.00"), total.getRevenuePerAvailableRoom());
        assertNull(calculator.total(List.of()).getOccupancyPercent());
    }

}
