package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * The pricing rules of one hotel. A new object has no surcharges and no discount, so every night costs the base price.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PricingSettingsDTO {

    @Builder.Default
    private BigDecimal weekendSurchargePercent = BigDecimal.ZERO;

    @Builder.Default
    private int longStayMinNights = 7;

    @Builder.Default
    private BigDecimal longStayDiscountPercent = BigDecimal.ZERO;

    @Builder.Default
    private List<PeakSeasonDTO> peakSeasons = new ArrayList<>();

}
