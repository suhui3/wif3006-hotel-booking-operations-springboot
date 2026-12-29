package edu.sabanciuniv.hotelbookingapp.service.impl;

import java.math.BigDecimal;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import edu.sabanciuniv.hotelbookingapp.domain.RefundCalculator;
import edu.sabanciuniv.hotelbookingapp.event.BookingCancelledEvent;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.SimulatedRefundService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SimulatedRefundServiceImpl implements SimulatedRefundService{

    private final PaymentService paymentService;
    private final RefundCalculator refundCalculator;
    
    @Override
    @Transactional
    public PaymentDTO refund(BookingDTO bookingDTO) {
        //check bookingId valid
            
        //check isPaid
        PaymentDTO paymentDTO = paymentService.findPaymentByBookingId(bookingDTO.getId())
            .orElseThrow(()-> new EntityNotFoundException("Payment not found for booking ID: "+bookingDTO.getId()));

        //if isPaid
        if(paymentDTO.getPaymentStatus() == PaymentStatus.COMPLETED){
            BigDecimal refundedAmount = refundCalculator.calculateRefundAmount(bookingDTO, paymentDTO);
            paymentDTO = paymentService.saveRefund(bookingDTO.getId(), refundedAmount);
        }
        return paymentDTO;
    }
    
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleBookingCancelled(BookingCancelledEvent event) {
        BookingDTO bookingDTO = event.bookingDTO();
        paymentService.findPaymentByBookingId(bookingDTO.getId())
                .filter(payment -> payment.getPaymentStatus() == PaymentStatus.COMPLETED)
                .ifPresent(payment -> refund(bookingDTO));
    }

}
