package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingInitiationDTO {

    private long hotelId;
    private LocalDate checkinDate;
    private LocalDate checkoutDate;
    private long durationDays;
    private List<RoomSelectionDTO> roomSelections = new ArrayList<>();

    // The price the customer saw. Both are set by the server from the quote, never by the browser.
    private BigDecimal totalPrice;
    private List<NightPriceDTO> nightPrices = new ArrayList<>();

}
