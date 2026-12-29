package edu.sabanciuniv.hotelbookingapp.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Component;

import edu.sabanciuniv.hotelbookingapp.model.dto.BillDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.UserDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;

@Component
public class BillCalculator {
    public BillDTO calculateBill(
            BookingDTO bookingDTO,
            HotelDTO hotelDTO,
            UserDTO userDTO,
            PaymentDTO paymentDTO,
            List<NightPriceDTO> nightPricesDTO
    ){
        long nights = ChronoUnit.DAYS.between(
            bookingDTO.getCheckinDate(),
            bookingDTO.getCheckoutDate()
        );

        BigDecimal subtotal = calculateSubtotal(nightPricesDTO);
        BigDecimal discountAmount = paymentDTO.getDiscountAmount() != null
            ? paymentDTO.getDiscountAmount()
            : BigDecimal.ZERO;
        BigDecimal totalPaid = paymentDTO.getTotalPrice() != null
            ? paymentDTO.getTotalPrice()
            : BigDecimal.ZERO;

        boolean isCancelledOrRefunded =
            bookingDTO.getStatus() == BookingStatus.CANCELLED
            || paymentDTO.getPaymentStatus() == PaymentStatus.REFUNDED;

        BigDecimal refundAmount = (paymentDTO.getPaymentStatus() == PaymentStatus.REFUNDED)
            ? totalPaid
            : BigDecimal.ZERO;

        BigDecimal netBalance = totalPaid.subtract(refundAmount);

        return BillDTO.builder()
            .booking(bookingDTO)
            .hotel(hotelDTO)
            .user(userDTO)
            .payment(paymentDTO)
            .nights(nights)
            .nightPrices(nightPricesDTO)
            .subtotal(subtotal)
            .discountAmount(discountAmount)
            .totalPaid(totalPaid)
            .refundAmount(refundAmount)
            .netBalance(netBalance)
            .generatedAt(LocalDateTime.now())
            .cancelledOrRefunded(isCancelledOrRefunded)
            .build();
    }

    public BigDecimal calculateSubtotal(List<NightPriceDTO> nightPricesDTO) {
        BigDecimal subtotal = BigDecimal.ZERO;
        if (nightPricesDTO != null) {
            for (NightPriceDTO nightPriceDTO : nightPricesDTO) {
                if (nightPriceDTO.getAmount() != null) {
                    subtotal = subtotal.add(nightPriceDTO.getAmount());
                }
            }
        }
        return subtotal;
    }
}
