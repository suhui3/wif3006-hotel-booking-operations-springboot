package edu.sabanciuniv.hotelbookingapp.exception;

public class InvalidRedemptionException extends IllegalArgumentException {
    public InvalidRedemptionException(String message) {
        super(message);
    }
}
