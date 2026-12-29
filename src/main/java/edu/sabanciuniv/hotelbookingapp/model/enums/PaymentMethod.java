package edu.sabanciuniv.hotelbookingapp.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PaymentMethod {

    CREDIT_CARD("Card"),
    FPX("FPX"),
    E_WALLET("E-wallet");

    private final String displayName;

}
