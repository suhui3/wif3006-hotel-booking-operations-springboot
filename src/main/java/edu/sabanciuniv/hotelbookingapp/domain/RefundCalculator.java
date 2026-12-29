package edu.sabanciuniv.hotelbookingapp.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;

@Component
public class RefundCalculator{
    private static final long FREE_CANCELLATION_HOURS = 48;

    public boolean isBeforeDeadline(LocalDate checkInDate, LocalDateTime cancelledAt){
        if (checkInDate == null) {
            return false;
        }
        LocalDateTime effectiveCancelledAt = (cancelledAt != null) ? cancelledAt : LocalDateTime.now();
        LocalDateTime deadline = checkInDate.atStartOfDay().minusHours(FREE_CANCELLATION_HOURS);
        return effectiveCancelledAt.isBefore(deadline);
    }

    public BigDecimal calculateRefundAmount(
            BookingDTO bookingDTO,
            PaymentDTO paymentDTO
    ) {
        if (paymentDTO == null || paymentDTO.getTotalPrice() == null
                || paymentDTO.getTotalPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (isBeforeDeadline(bookingDTO.getCheckinDate(), bookingDTO.getCancelledAt())) {
            return paymentDTO.getTotalPrice().setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}