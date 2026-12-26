package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Takes the long-stay discount off every night of a stay that is long enough.
 */
public class LongStayRule implements PricingRule {

    @Override
    public int order() {
        return 3;
    }

    @Override
    public BigDecimal apply(BigDecimal price, LocalDate night, long stayNights, PricingSettingsDTO settings) {
        return stayNights >= settings.getLongStayMinNights()
                ? PricingRule.changeByPercent(price, settings.getLongStayDiscountPercent().negate())
                : price;
    }

}
