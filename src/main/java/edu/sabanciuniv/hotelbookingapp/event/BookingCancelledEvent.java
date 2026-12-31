package edu.sabanciuniv.hotelbookingapp.event;

import java.math.BigDecimal;

/**
 * Published by BookingService when a booking is cancelled (UC-13), in the transaction of the cancellation.
 *
 * @param refund the amount the guest gets back, or zero if no refund applies
 */
public record BookingCancelledEvent(Long bookingId, BigDecimal refund) {
}
