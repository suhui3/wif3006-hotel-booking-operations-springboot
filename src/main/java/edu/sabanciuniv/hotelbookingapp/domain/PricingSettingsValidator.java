package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.PeakSeasonDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks the pricing settings before they are saved. Plain Java, so the same class can be used in the OSGi version.
 */
public class PricingSettingsValidator {

    public static final int MAX_NAME_LENGTH = 50;

    private static final BigDecimal MAX_PERCENT = BigDecimal.valueOf(100);

    /**
     * Returns an error message for each invalid field, for example "peakSeasons[0].endDate". Empty if all are valid.
     */
    public Map<String, String> validate(PricingSettingsDTO settings) {
        Map<String, String> errors = new LinkedHashMap<>();
        checkPercent("weekendSurchargePercent", settings.getWeekendSurchargePercent(), errors);
        checkPercent("longStayDiscountPercent", settings.getLongStayDiscountPercent(), errors);

        List<PeakSeasonDTO> seasons = settings.getPeakSeasons();
        for (int i = 0; i < seasons.size(); i++) {
            checkSeason("peakSeasons[" + i + "].", seasons.get(i), seasons.subList(0, i), errors);
        }
        return errors;
    }

    private void checkSeason(String path, PeakSeasonDTO season, List<PeakSeasonDTO> earlierSeasons, Map<String, String> errors) {
        if (season.getName() == null || season.getName().isBlank()) {
            errors.put(path + "name", "Enter a name");
        } else if (season.getName().strip().length() > MAX_NAME_LENGTH) {
            errors.put(path + "name", "Use at most " + MAX_NAME_LENGTH + " characters");
        }
        checkPercent(path + "increasePercent", season.getIncreasePercent(), errors);

        if (season.getStartDate() == null) {
            errors.put(path + "startDate", "Enter a start date");
        }
        if (season.getEndDate() == null) {
            errors.put(path + "endDate", "Enter an end date");
        }
        if (!hasValidDates(season)) {
            errors.putIfAbsent(path + "endDate", "The end date cannot be before the start date");
            return;
        }
        // Both end dates are peak nights, so two seasons cannot share a date
        earlierSeasons.stream()
                .filter(this::hasValidDates)
                .filter(earlier -> !season.getStartDate().isAfter(earlier.getEndDate())
                        && !season.getEndDate().isBefore(earlier.getStartDate()))
                .findFirst()
                .ifPresent(earlier -> errors.put(path + "startDate", "These dates overlap with "
                        + earlier.getStartDate() + " to " + earlier.getEndDate()));
    }

    private boolean hasValidDates(PeakSeasonDTO season) {
        return season.getStartDate() != null && season.getEndDate() != null
                && !season.getStartDate().isAfter(season.getEndDate());
    }

    private void checkPercent(String field, BigDecimal percent, Map<String, String> errors) {
        if (percent == null || percent.signum() < 0 || percent.compareTo(MAX_PERCENT) > 0) {
            errors.put(field, "Enter a percentage from 0 to 100");
        } else if (percent.stripTrailingZeros().scale() > 2) {
            errors.put(field, "Use at most 2 decimals");
        }
    }

}
