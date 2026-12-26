package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * A higher room type offered in place of a sold-out one. The prices are for all rooms and the whole stay.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpgradeSuggestionDTO {

    private RoomType requestedType;

    private RoomType upgradeType;

    private int quantity;

    private BigDecimal requestedPrice;

    private BigDecimal upgradePrice;

    // Upgrade price - requested price. Negative if the upgrade is cheaper.
    private BigDecimal priceDifference;

    // The price of the upgrade, night by night
    private List<NightPriceDTO> upgradeNightPrices;

}
