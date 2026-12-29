package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.enums.FpxBank;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.service.PaymentGateway;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Simulated FPX bank transfer. Declines the test bank and accepts every other bank.
 */
@Component
public class FpxPaymentGateway implements PaymentGateway {

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.FPX;
    }

    @Override
    public PaymentResult charge(PaymentDetailsDTO details, BigDecimal amount) {
        return details.getFpxBank() == FpxBank.TEST_DECLINE
                ? PaymentResult.declined(getMethod(), "Your bank declined the FPX payment.")
                : PaymentResult.approved(getMethod());
    }

}
