package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * Prices each night of a stay with the pricing rules it is given. Plain Java, so the same class can be used in
 * the OSGi version.
 */
public class PricingCalculator {

    private final List<PricingRule> rules;

    public PricingCalculator(List<PricingRule> rules) {
        this.rules = rules.stream().sorted(Comparator.comparingInt(PricingRule::order)).toList();
    }

    /**
     * One line for each night from check-in up to, but not including, check-out. The price of one room is rounded
     * before it is multiplied by the quantity, so the lines always add up to the total.
     */
    public List<NightPriceDTO> priceNights(RoomType roomType, int quantity, BigDecimal basePrice,
                                           LocalDate checkinDate, LocalDate checkoutDate, PricingSettingsDTO settings) {
        BigDecimal baseRate = roundMoney(basePrice);
        long stayNights = ChronoUnit.DAYS.between(checkinDate, checkoutDate);

        return checkinDate.datesUntil(checkoutDate).map(night -> {
            BigDecimal price = baseRate;
            for (PricingRule rule : rules) {
                price = rule.apply(price, night, stayNights, settings);
            }
            price = roundMoney(price);
            return new NightPriceDTO(night, roomType, quantity, baseRate, price.subtract(baseRate),
                    price.multiply(BigDecimal.valueOf(quantity)));
        }).toList();
    }

    private static BigDecimal roundMoney(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

}
