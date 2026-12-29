package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Payment;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.util.Optional;

public interface PaymentService {

    /**
     * Charges the total minus the discount with the chosen payment method (UC-12). A declined payment is saved without
     * a booking, and stays saved when the caller's transaction is rolled back.
     *
     * @throws edu.sabanciuniv.hotelbookingapp.exception.PaymentDeclinedException if declined. The message can be shown to the user.
     */
    PaymentResult charge(PaymentDetailsDTO details, BigDecimal total, BigDecimal discount);

    /**
     * Saves the completed payment of a booking.
     */
    Payment savePayment(Booking booking, BigDecimal total, BigDecimal discount, PaymentResult result);

    /**
     * Records a simulated refund on the payment (UC-13).
     */
    void refund(Payment payment, BigDecimal amount);

    /**
     * Saves a completed card payment without a discount, for demo data.
     */
    Payment savePayment(BookingInitiationDTO bookingInitiationDTO, Booking booking);

    Optional<PaymentDTO> findPaymentByBookingId(Long bookingId);

    PaymentDTO saveRefund(Long bookingId, BigDecimal refundAmount);
}
