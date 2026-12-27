package edu.sabanciuniv.hotelbookingapp.service;

public interface EmailService {
    void sendPasswordReset(String recipient, String token);
}
