package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PeakSeasonDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Base price 120, weekend +20%, peak season +30% from 20 Dec to 3 Jan, long stay -10% from 7 nights.
 */
class PricingCalculatorTest {

    // In the wrong order on purpose: the calculator sorts them
    private final PricingCalculator calculator =
            new PricingCalculator(List.of(new LongStayRule(), new WeekendRule(), new PeakSeasonRule()));

    private final PricingSettingsDTO settings = PricingSettingsDTO.builder()
            .weekendSurchargePercent(new BigDecimal("20"))
            .longStayDiscountPercent(new BigDecimal("10"))
            .peakSeasons(List.of(new PeakSeasonDTO("Christmas", LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 3), new BigDecimal("30"))))
            .build();

    @Test
    void weekdayNightsCostTheBasePrice() {
        // Mon 11 - Wed 13 Jan
        assertEquals(List.of("120.00", "120.00"), amounts("120", 1, "2027-01-11", "2027-01-13", settings));
    }

    @Test
    void fridayAndSaturdayNightsHaveTheWeekendSurcharge() {
        // Thu 14 - Mon 18 Jan
        assertEquals(List.of("120.00", "144.00", "144.00", "120.00"), amounts("120", 1, "2027-01-14", "2027-01-18", settings));
    }

    @Test
    void weekendSurchargeIsAddedToThePeakPrice() {
        // Fri 1 - Mon 4 Jan: total 530.40
        assertEquals(List.of("187.20", "187.20", "156.00"), amounts("120", 1, "2027-01-01", "2027-01-04", settings));
    }

    @Test
    void peakSeasonIncludesItsFirstAndLastNight() {
        // Sat 19 - Mon 21 Dec, then Sun 3 - Tue 5 Jan
        assertEquals(List.of("144.00", "156.00"), amounts("120", 1, "2026-12-19", "2026-12-21", settings));
        assertEquals(List.of("156.00", "120.00"), amounts("120", 1, "2027-01-03", "2027-01-05", settings));
    }

    @Test
    void sevenNightsGetTheLongStayDiscountOnEveryNight() {
        // Mon 11 - Mon 18 Jan: total 799.20
        assertEquals(List.of("108.00", "108.00", "108.00", "108.00", "129.60", "129.60", "108.00"),
                amounts("120", 1, "2027-01-11", "2027-01-18", settings));
    }

    @Test
    void sixNightsGetNoLongStayDiscount() {
        assertEquals(List.of("120.00", "120.00", "120.00", "120.00", "144.00", "144.00"),
                amounts("120", 1, "2027-01-11", "2027-01-17", settings));
    }

    @Test
    void newSettingsDoNotChangeThePrice() {
        // Fri 1 - Fri 8 Jan
        List<String> amounts = amounts("120", 1, "2027-01-01", "2027-01-08", new PricingSettingsDTO());

        assertEquals(Collections.nCopies(7, "120.00"), amounts);
    }

    @Test
    void thePriceOfOneRoomIsRoundedBeforeTheQuantity() {
        // 33.33 + 20% = 39.996 for one room, so 3 rooms cost 3 x 40.00 and not 119.99
        NightPriceDTO line = calculator.priceNights(RoomType.DOUBLE, 3, new BigDecimal("33.33"),
                LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 16), settings).get(0);

        assertEquals(new NightPriceDTO(LocalDate.of(2027, 1, 15), RoomType.DOUBLE, 3,
                new BigDecimal("33.33"), new BigDecimal("6.67"), new BigDecimal("120.00")), line);
    }

    @Test
    void discountGivesANegativeAdjustment() {
        NightPriceDTO monday = calculator.priceNights(RoomType.SINGLE, 1, new BigDecimal("120"),
                LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 18), settings).get(0);

        assertEquals(new BigDecimal("-12.00"), monday.getAdjustment());
    }

    private List<String> amounts(String basePrice, int quantity, String checkin, String checkout, PricingSettingsDTO settings) {
        return calculator.priceNights(RoomType.SINGLE, quantity, new BigDecimal(basePrice),
                        LocalDate.parse(checkin), LocalDate.parse(checkout), settings).stream()
                .map(line -> line.getAmount().toString())
                .toList();
    }

}
