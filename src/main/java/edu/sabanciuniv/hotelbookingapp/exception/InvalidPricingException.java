package edu.sabanciuniv.hotelbookingapp.exception;

import lombok.Getter;

import java.util.Map;

/**
 * Thrown when pricing settings are not saved because a value is invalid.
 */
@Getter
public class InvalidPricingException extends RuntimeException {

    // Field, for example "peakSeasons[0].endDate", and its error message
    private final Map<String, String> fieldErrors;

    public InvalidPricingException(Map<String, String> fieldErrors) {
        super("Invalid pricing settings: " + fieldErrors);
        this.fieldErrors = fieldErrors;
    }

}
