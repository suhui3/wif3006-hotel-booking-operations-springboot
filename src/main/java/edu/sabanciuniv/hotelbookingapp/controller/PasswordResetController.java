package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.service.PasswordResetService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.Objects;

@Controller
@RequiredArgsConstructor
public class PasswordResetController {
    private final PasswordResetService passwordResetService;

    @GetMapping("/forgot-password")
    public String showRequestForm(@ModelAttribute("requestForm") RequestForm form) {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String requestReset(@Valid @ModelAttribute("requestForm") RequestForm form, BindingResult errors,
                               RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            return "forgot-password";
        }
        passwordResetService.requestReset(form.getEmail());
        redirect.addFlashAttribute("resetRequested", true);
        return "redirect:/forgot-password";
    }

    @GetMapping({"/reset-password", "/reset-password/{token}"})
    public String showResetForm(@PathVariable(required = false) String token,
                                @ModelAttribute("passwordForm") PasswordForm form,
                                Model model, HttpServletResponse response) {
        setResetModel(token, model, response);
        return "reset-password";
    }

    @PostMapping("/reset-password/{token}")
    public String reset(@PathVariable String token, @Valid @ModelAttribute("passwordForm") PasswordForm form,
                        BindingResult errors, Model model, HttpServletResponse response, RedirectAttributes redirect) {
        boolean valid = setResetModel(token, model, response);
        if (!valid) {
            return "reset-password";
        }
        if (!Objects.equals(form.getPassword(), form.getConfirmation())) {
            errors.rejectValue("confirmation", "reset.confirmation.mismatch", "Enter matching passwords.");
        }
        if (errors.hasErrors()) {
            return "reset-password";
        }
        if (!passwordResetService.resetPassword(token, form.getPassword())) {
            model.addAttribute("validToken", false);
            return "reset-password";
        }
        redirect.addFlashAttribute("passwordReset", true);
        return "redirect:/login";
    }

    private boolean setResetModel(String token, Model model, HttpServletResponse response) {
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store");
        boolean valid = token != null && passwordResetService.isValid(token);
        model.addAttribute("validToken", valid);
        model.addAttribute("token", token);
        return valid;
    }

    @Data
    public static class RequestForm {
        @NotBlank(message = "Enter your registered email address.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 254)
        private String email;
    }

    @Data
    public static class PasswordForm {
        @NotBlank(message = "Enter a new password.")
        @Size(min = 6, max = 20, message = "Password must be between 6 and 20 characters.")
        private String password;

        @NotBlank(message = "Confirm your new password.")
        private String confirmation;
    }
}
