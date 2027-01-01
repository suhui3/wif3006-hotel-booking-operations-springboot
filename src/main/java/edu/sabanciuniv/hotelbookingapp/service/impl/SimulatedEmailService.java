package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

@Service
@Slf4j
public class SimulatedEmailService implements EmailService {
    private final String publicBaseUrl;

    // By default the link opens this app, also if it runs on another port
    public SimulatedEmailService(
            @Value("${app.password-reset.base-url:http://localhost:${server.port:8080}}") String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    @Override
    public void sendPasswordReset(String recipient, String token) {
        String link = UriComponentsBuilder.fromUriString(publicBaseUrl)
                .pathSegment("reset-password", token).build().toUriString();
        log.info("Simulated password reset email to {}: {}", recipient, link);
    }
}
