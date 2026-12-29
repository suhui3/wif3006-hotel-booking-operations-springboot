package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Payment;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;

import java.math.BigDecimal;
import java.util.Optional;

public interface PaymentService {

    Payment savePayment(BookingInitiationDTO bookingInitiationDTO, Booking booking);

    Payment savePayment(BookingInitiationDTO bookingInitiationDTO, Booking booking, BigDecimal discount);

    Optional<PaymentDTO> findPaymentByBookingId(Long bookingId);
}
