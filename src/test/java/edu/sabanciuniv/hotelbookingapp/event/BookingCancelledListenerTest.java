package edu.sabanciuniv.hotelbookingapp.event;

import edu.sabanciuniv.hotelbookingapp.model.Payment;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The whole cancellation, with the database, is tested in CancellationPagesTest.
 */
class BookingCancelledListenerTest {

    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final PaymentService paymentService = mock(PaymentService.class);
    private final LoyaltyService loyaltyService = mock(LoyaltyService.class);
    private final BookingCancelledListener listener =
            new BookingCancelledListener(paymentRepository, paymentService, loyaltyService);

    @Test
    void aRefundIsRecordedAndThePointsAreReturned() {
        Payment payment = new Payment();
        when(paymentRepository.findByBookingId(7L)).thenReturn(Optional.of(payment));

        listener.refund(new BookingCancelledEvent(7L, new BigDecimal("290")));

        verify(paymentService).refund(payment, new BigDecimal("290"));
        verify(loyaltyService).returnPoints(7L);
    }

    @Test
    void withoutARefundNothingHappens() {
        listener.refund(new BookingCancelledEvent(7L, BigDecimal.ZERO));

        verifyNoInteractions(paymentRepository, paymentService, loyaltyService);
    }

    @Test
    void aMissingPaymentIsAnErrorAndNoPointsAreReturned() {
        when(paymentRepository.findByBookingId(7L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> listener.refund(new BookingCancelledEvent(7L, BigDecimal.TEN)));

        verifyNoInteractions(paymentService, loyaltyService);
    }

}
