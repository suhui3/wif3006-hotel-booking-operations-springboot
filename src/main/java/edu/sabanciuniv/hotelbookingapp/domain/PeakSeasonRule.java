package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Raises the base price on every night of a peak season. The end date is the last peak night.
 */
public class PeakSeasonRule implements PricingRule {

    @Override
    public int order() {
        return 1;
    }

    @Override
    public BigDecimal apply(BigDecimal price, LocalDate night, long stayNights, PricingSettingsDTO settings) {
        return settings.getPeakSeasons().stream()
                .filter(season -> !night.isBefore(season.getStartDate()) && !night.isAfter(season.getEndDate()))
                .findFirst()  // seasons never overlap, see PricingSettingsValidator
                .map(season -> PricingRule.changeByPercent(price, season.getIncreasePercent()))
                .orElse(price);
    }

}
