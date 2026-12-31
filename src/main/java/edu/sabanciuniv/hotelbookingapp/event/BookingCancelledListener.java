package edu.sabanciuniv.hotelbookingapp.event;

import edu.sabanciuniv.hotelbookingapp.model.Payment;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the refund and returns the loyalty points of a cancelled booking (UC-13).
 */
@Component
@RequiredArgsConstructor
public class BookingCancelledListener {

    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final LoyaltyService loyaltyService;

    // Runs in the transaction of the cancellation, so an error here also undoes the cancellation (E5.1)
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void refund(BookingCancelledEvent event) {
        if (event.refund().signum() <= 0) {
            return;
        }
        Payment payment = paymentRepository.findByBookingId(event.bookingId())
                .orElseThrow(() -> new EntityNotFoundException("No payment found for booking ID: " + event.bookingId()));
        paymentService.refund(payment, event.refund());
        loyaltyService.returnPoints(event.bookingId());
    }

}
