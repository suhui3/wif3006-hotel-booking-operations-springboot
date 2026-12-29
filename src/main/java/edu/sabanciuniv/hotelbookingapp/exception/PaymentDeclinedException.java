package edu.sabanciuniv.hotelbookingapp.exception;

public class PaymentDeclinedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PaymentDeclinedException(String message) {
        super(message);
    }

}
