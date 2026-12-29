package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;

import java.math.BigDecimal;

/**
 * One simulated way to pay (UC-12). No real money moves. PaymentService receives every implementation as a list, so a
 * new payment method only needs a new implementation.
 */
public interface PaymentGateway {

    PaymentMethod getMethod();

    PaymentResult charge(PaymentDetailsDTO details, BigDecimal amount);

}
