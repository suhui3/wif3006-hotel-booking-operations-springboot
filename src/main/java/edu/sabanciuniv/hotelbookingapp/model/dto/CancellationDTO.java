package edu.sabanciuniv.hotelbookingapp.model.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What happens if this booking is cancelled today. The refund is 0 after the last free day.
 */
public record CancellationDTO(BookingDTO booking, BigDecimal refundAmount, LocalDate lastFreeDay) {

    public boolean isRefunded() {
        return refundAmount.signum() > 0;
    }

}
