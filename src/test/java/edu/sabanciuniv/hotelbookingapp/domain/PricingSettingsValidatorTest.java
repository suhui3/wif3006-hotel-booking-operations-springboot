package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.PeakSeasonDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PricingSettingsValidatorTest {

    private final PricingSettingsValidator validator = new PricingSettingsValidator();

    @Test
    void acceptsTheSmallestAndLargestPercentages() {
        assertEquals(Map.of(), validator.validate(new PricingSettingsDTO()));
        assertEquals(Map.of(), validator.validate(percentages("100", "100.00")));
        assertEquals(Map.of(), validator.validate(percentages("12.5", "0.01")));
    }

    @Test
    void rejectsInvalidPercentages() {
        Set<String> bothFields = Set.of("weekendSurchargePercent", "longStayDiscountPercent");

        assertEquals(bothFields, validator.validate(percentages("-0.01", "100.01")).keySet());
        assertEquals(bothFields, validator.validate(percentages("1.234", null)).keySet());
    }

    @Test
    void acceptsSeasonsNextToEachOtherAndASeasonOfOneNight() {
        assertEquals(Map.of(), errors(season("2027-01-01", "2027-01-03"), season("2027-01-04", "2027-01-04"),
                season("2026-12-20", "2026-12-31")));
    }

    @Test
    void rejectsSeasonsThatShareADate() {
        Map<String, String> error = Map.of("peakSeasons[1].startDate", "These dates overlap with 2027-01-10 to 2027-01-20");

        assertEquals(error, errors(season("2027-01-10", "2027-01-20"), season("2027-01-20", "2027-01-25")));
        assertEquals(error, errors(season("2027-01-10", "2027-01-20"), season("2027-01-05", "2027-01-10")));
        assertEquals(error, errors(season("2027-01-10", "2027-01-20"), season("2027-01-12", "2027-01-13")));
        assertEquals(error, errors(season("2027-01-10", "2027-01-20"), season("2027-01-01", "2027-01-31")));
    }

    @Test
    void rejectsAnEndDateBeforeTheStartDate() {
        assertEquals(Map.of("peakSeasons[0].endDate", "The end date cannot be before the start date"),
                errors(season("2027-01-10", "2027-01-09")));
    }

    @Test
    void reportsEveryMissingValue() {
        assertEquals(Set.of("peakSeasons[0].name", "peakSeasons[0].startDate", "peakSeasons[0].endDate", "peakSeasons[0].increasePercent"),
                errors(new PeakSeasonDTO()).keySet());
    }

    @Test
    void rejectsANameThatIsTooLong() {
        PeakSeasonDTO season = season("2027-01-01", "2027-01-02");
        season.setName("x".repeat(51));

        assertEquals(Set.of("peakSeasons[0].name"), errors(season).keySet());
    }

    private Map<String, String> errors(PeakSeasonDTO... seasons) {
        return validator.validate(PricingSettingsDTO.builder().peakSeasons(List.of(seasons)).build());
    }

    private PeakSeasonDTO season(String start, String end) {
        return new PeakSeasonDTO("Season", LocalDate.parse(start), LocalDate.parse(end), BigDecimal.TEN);
    }

    private PricingSettingsDTO percentages(String weekend, String longStay) {
        return PricingSettingsDTO.builder()
                .weekendSurchargePercent(new BigDecimal(weekend))
                .longStayDiscountPercent(longStay == null ? null : new BigDecimal(longStay))
                .build();
    }

}
