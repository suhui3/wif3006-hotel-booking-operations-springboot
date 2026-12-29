package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.exception.PaymentDeclinedException;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Payment;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.Currency;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.service.PaymentGateway;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final List<PaymentGateway> gateways;
    private final PlatformTransactionManager transactionManager;

    @Override
    public PaymentResult charge(PaymentDetailsDTO details, BigDecimal total, BigDecimal discount) {
        PaymentGateway gateway = gateways.stream()
                .filter(candidate -> candidate.getMethod() == details.getPaymentMethod())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Choose a payment method"));

        PaymentResult result = gateway.charge(details, total.subtract(discount));
        if (!result.isApproved()) {
            saveDeclinedPayment(total, discount, result);
            throw new PaymentDeclinedException(result.declineReason());
        }
        return result;
    }

    // In its own transaction, because the caller's transaction is rolled back (E5.1)
    private void saveDeclinedPayment(BigDecimal total, BigDecimal discount, PaymentResult result) {
        TransactionTemplate ownTransaction = new TransactionTemplate(transactionManager);
        ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        ownTransaction.executeWithoutResult(status -> save(null, total, discount, result));
    }

    @Override
    public Payment savePayment(Booking booking, BigDecimal total, BigDecimal discount, PaymentResult result) {
        return save(booking, total, discount, result);
    }

    @Override
    public void refund(Payment payment, BigDecimal amount) {
        payment.setPaymentStatus(PaymentStatus.REFUNDED);
        payment.setRefundAmount(amount);
        payment.setRefundedAt(LocalDateTime.now());
        paymentRepository.save(payment);
        log.info("Payment with transaction ID {} is refunded", payment.getTransactionId());
    }

    @Override
    public Payment savePayment(BookingInitiationDTO bookingInitiationDTO, Booking booking) {
        return save(booking, bookingInitiationDTO.getTotalPrice(), BigDecimal.ZERO,
                PaymentResult.approved(PaymentMethod.CREDIT_CARD));
    }

    private Payment save(Booking booking, BigDecimal total, BigDecimal discount, PaymentResult result) {
        Payment payment = paymentRepository.save(Payment.builder()
                .transactionId(result.transactionId())
                .booking(booking)
                .totalPrice(total.subtract(discount))
                .discountAmount(discount)
                .paymentStatus(result.isApproved() ? PaymentStatus.COMPLETED : PaymentStatus.FAILED)
                .paymentMethod(result.method())
                .currency(Currency.USD) // Default to USD
                .build());
        log.info("{} payment saved as {} with transaction ID: {}", payment.getPaymentMethod(),
                payment.getPaymentStatus(), payment.getTransactionId());
        return payment;
    }

    @Override
    public Optional<PaymentDTO> findPaymentByBookingId(Long bookingId) {
        return paymentRepository.findByBookingId(bookingId)
                .map(this::mapToPaymentDTO);

    }
    private PaymentDTO mapToPaymentDTO(Payment payment) {
        return PaymentDTO.builder()
                .transactionId(payment.getTransactionId())
                .paymentMethod(payment.getPaymentMethod())
                .paymentStatus(payment.getPaymentStatus())
                .totalPrice(payment.getTotalPrice())
                .discountAmount(payment.getDiscountAmount())
                .refundAmount(payment.getRefundAmount())
                .currency(payment.getCurrency())
                .paymentDate(payment.getPaymentDate())
                .refundAt(payment.getRefundedAt())
                .refundAmount(payment.getRefundAmount())
                .build();
    }

    @Override
    @Transactional
    public PaymentDTO saveRefund(Long bookingId, BigDecimal refundAmount) {
        Payment payment = paymentRepository.findByBookingId(bookingId)
            .orElseThrow(()-> new EntityNotFoundException("Payment for booking ID: "+bookingId+" not found"));
        payment.setPaymentStatus(PaymentStatus.REFUNDED);
        payment.setRefundAmount(refundAmount);
        payment.setRefundedAt(LocalDateTime.now());
        Payment savedPayment = paymentRepository.save(payment);
        log.info("Refund recorded for transaction ID: {}, amount: {}", savedPayment.getTransactionId(), refundAmount);
        return mapToPaymentDTO(savedPayment);
    }
}
