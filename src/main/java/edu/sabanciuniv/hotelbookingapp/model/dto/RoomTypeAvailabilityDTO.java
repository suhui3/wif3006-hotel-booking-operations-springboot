package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomTypeAvailabilityDTO {

    private RoomType roomType;

    private int capacity;

    private int availableRooms;

    // Base price, before the pricing rules
    private double pricePerNight;

    // One room for the whole stay, with the pricing rules
    private BigDecimal stayPrice;

    private List<NightPriceDTO> nightPrices;

}
