package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.service.PaymentGateway;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Simulated card payment. Declines one test card and accepts every other valid card.
 */
@Component
public class CardPaymentGateway implements PaymentGateway {

    public static final String DECLINED_CARD = "4000000000000002";

    @Override
    public PaymentMethod getMethod() {
        return PaymentMethod.CREDIT_CARD;
    }

    @Override
    public PaymentResult charge(PaymentDetailsDTO details, BigDecimal amount) {
        return DECLINED_CARD.equals(details.getCardNumber())
                ? PaymentResult.declined(getMethod(), "Your card was declined.")
                : PaymentResult.approved(getMethod());
    }

}
