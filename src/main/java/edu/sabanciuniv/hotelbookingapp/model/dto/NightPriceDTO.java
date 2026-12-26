package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The price of one night for all rooms of one type: amount = (baseRate + adjustment) x quantity.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NightPriceDTO {

    private LocalDate night;

    private RoomType roomType;

    private int quantity;

    // For one room
    private BigDecimal baseRate;

    // For one room: what the pricing rules added, or took off if negative
    private BigDecimal adjustment;

    private BigDecimal amount;

}
