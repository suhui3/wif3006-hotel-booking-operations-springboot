package edu.sabanciuniv.hotelbookingapp.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AvailabilityCalculatorTest {

    private static final LocalDate MON = LocalDate.of(2027, 1, 11);
    private static final LocalDate TUE = MON.plusDays(1);
    private static final LocalDate WED = MON.plusDays(2);

    private final AvailabilityCalculator calculator = new AvailabilityCalculator();

    @Test
    void freeRoomsAreNumberedRoomsMinusOutOfOrderMinusBooked() {
        assertEquals(Map.of(MON, 6, TUE, 7),
                calculator.freeRoomsPerNight(10, Map.of(MON, 1), Map.of(MON, 3, TUE, 3)));
    }

    @Test
    void freeRoomsNeverGoBelowZero() {
        assertEquals(Map.of(MON, 0), calculator.freeRoomsPerNight(2, Map.of(MON, 1), Map.of(MON, 3)));
    }

    @Test
    void oneFullNightMakesTheStaySoldOut() {
        assertEquals(0, calculator.freeRoomsForStay(Map.of(MON, 5, TUE, 0, WED, 4)));
        assertEquals(4, calculator.freeRoomsForStay(Map.of(MON, 5, WED, 4)));
    }

    @Test
    void stayWithoutNightsIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> calculator.freeRoomsForStay(Map.of()));
    }

}
