package edu.sabanciuniv.hotelbookingapp.service;

public interface PasswordResetService {
    void requestReset(String email);

    boolean isValid(String token);

    boolean resetPassword(String token, String newPassword);
}
