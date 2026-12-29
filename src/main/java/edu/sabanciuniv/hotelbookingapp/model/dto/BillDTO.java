package edu.sabanciuniv.hotelbookingapp.model.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillDTO {
    
    //info
    private BookingDTO booking;
    private HotelDTO hotel;
    private UserDTO user;
    private PaymentDTO payment;
    private long nights;

    //price
    private List<NightPriceDTO> nightPrices;

    private BigDecimal subtotal; 
    private BigDecimal discountAmount;
    private BigDecimal totalPaid;
    private BigDecimal refundAmount;
    private BigDecimal netBalance;

    private LocalDateTime generatedAt;
    private boolean cancelledOrRefunded;

}
