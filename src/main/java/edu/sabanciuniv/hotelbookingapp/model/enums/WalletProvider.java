package edu.sabanciuniv.hotelbookingapp.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * The providers of the simulated e-wallet payment.
 */
@Getter
@AllArgsConstructor
public enum WalletProvider {

    TOUCH_N_GO("Touch 'n Go eWallet"),
    GRABPAY("GrabPay"),
    BOOST("Boost");

    private final String displayName;

}
