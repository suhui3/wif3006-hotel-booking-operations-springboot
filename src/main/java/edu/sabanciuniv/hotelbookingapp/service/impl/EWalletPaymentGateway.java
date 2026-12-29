package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.service.PaymentGateway;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Simulated e-wallet payment. Declines one test phone number and accepts every other valid number.
 */
@Component
public class EWalletPaymentGateway implements PaymentGateway {

    public static final String DECLINED_PHONE = "0100000000";

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.E_WALLET;
    }

    @Override
    public PaymentResult charge(PaymentDetailsDTO details, BigDecimal amount) {
        return DECLINED_PHONE.equals(details.getWalletPhone())
                ? PaymentResult.declined(getMethod(), "Your e-wallet declined the payment.")
                : PaymentResult.approved(getMethod());
    }

}
