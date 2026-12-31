package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotelSearchCriteria {

    // For the whole stay, both included
    private BigDecimal minPrice;
    private BigDecimal maxPrice;

    private Double minimumRating;
    private String sort;
}
