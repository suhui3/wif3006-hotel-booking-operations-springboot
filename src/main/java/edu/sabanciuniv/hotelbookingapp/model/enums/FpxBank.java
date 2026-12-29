package edu.sabanciuniv.hotelbookingapp.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * The banks of the simulated FPX payment.
 */
@Getter
@AllArgsConstructor
public enum FpxBank {

    MAYBANK("Maybank"),
    CIMB("CIMB Bank"),
    PUBLIC_BANK("Public Bank"),
    RHB("RHB Bank"),
    TEST_DECLINE("Test bank (always declines)");

    private final String displayName;

}
