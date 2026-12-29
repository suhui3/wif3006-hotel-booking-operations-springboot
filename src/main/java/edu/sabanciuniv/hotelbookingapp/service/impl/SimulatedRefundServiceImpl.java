package edu.sabanciuniv.hotelbookingapp.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.sabanciuniv.hotelbookingapp.domain.RefundPolicy;
import edu.sabanciuniv.hotelbookingapp.event.BookingCancelledEvent;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.SimulatedRefundService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SimulatedRefundServiceImpl implements SimulatedRefundService {

    private final PaymentService paymentService;
    private final LoyaltyService loyaltyService;
    private final RefundPolicy refundPolicy = new RefundPolicy();

    @Override
    @Transactional
    public PaymentDTO refund(BookingDTO booking, BookingStatusTrigger cancelledBy) {
        PaymentDTO payment = paymentService.findPaymentByBookingId(booking.getId()).orElse(null);
        if (payment == null || payment.getPaymentStatus() != PaymentStatus.COMPLETED) {
            return payment;
        }
        BigDecimal amount = refundPolicy.refundFor(payment.getTotalPrice(),
                cancelledBy, booking.getCheckinDate(), LocalDate.now());
        if (amount.signum() > 0) {
            payment = paymentService.saveRefund(booking.getId(), amount);
            loyaltyService.returnPoints(booking.getId());
        }
        return payment;
    }

    @EventListener
    @Transactional
    public void handleBookingCancelled(BookingCancelledEvent event) {
        refund(event.bookingDTO(), event.cancelledBy());
    }
}