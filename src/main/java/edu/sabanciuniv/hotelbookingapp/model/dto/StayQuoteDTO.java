package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StayQuoteDTO {

    private Long hotelId;

    private LocalDate checkinDate;

    private LocalDate checkoutDate;

    // One line per room type and night: lowest room type first, then by date
    private List<NightPriceDTO> lines;

    private BigDecimal total;

}
