package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.service.impl.SimulatedEmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The reset link must open the running app (UC-02).
 */
@ExtendWith(OutputCaptureExtension.class)
class SimulatedEmailServiceTest {

    private final ApplicationContextRunner app = new ApplicationContextRunner().withBean(SimulatedEmailService.class);

    @Test
    void theLinkUsesTheDefaultPort(CapturedOutput output) {
        sendWith(app);
        assertTrue(output.getAll().contains("http://localhost:8080/reset-password/abc"));
    }

    @Test
    void theLinkUsesTheConfiguredPort(CapturedOutput output) {
        sendWith(app.withPropertyValues("server.port=8081"));
        assertTrue(output.getAll().contains("http://localhost:8081/reset-password/abc"));
    }

    @Test
    void aPublicAddressReplacesTheDefault(CapturedOutput output) {
        sendWith(app.withPropertyValues("app.password-reset.base-url=https://hotel.example"));
        assertTrue(output.getAll().contains("https://hotel.example/reset-password/abc"));
    }

    private void sendWith(ApplicationContextRunner runner) {
        runner.run(context -> context.getBean(EmailService.class).sendPasswordReset("guest@hotel.com", "abc"));
    }

}
