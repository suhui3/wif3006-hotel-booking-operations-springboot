package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * The stored night prices of one room type, added up.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoomTypeRevenueDTO {

    private RoomType roomType;

    private long roomNights;

    private BigDecimal revenue;

}
