package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.service.ServiceRequestService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/customer/bookings")
@RequiredArgsConstructor
@Slf4j
public class CustomerServiceRequestController {

    private static final String BOOKING_PAGE = "redirect:/customer/bookings/{id}";

    private final ServiceRequestService serviceRequestService;
    private final UserService userService;

    @PostMapping("/{id}/service-requests")
    public String createServiceRequest(
            @PathVariable Long id,
            @Valid @ModelAttribute("serviceRequestSubmissionDTO")
                    ServiceRequestSubmissionDTO submission,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    bindingResult.getFieldError() == null
                            ? "The service request could not be submitted."
                            : bindingResult.getFieldError().getDefaultMessage());
            return BOOKING_PAGE;
        }

        try {
            serviceRequestService.createForCustomer(id, getCurrentCustomerId(), submission);
            redirectAttributes.addFlashAttribute("successMessage", "Your service request has been submitted.");
        } catch (EntityNotFoundException e) {
            log.warn("Booking ID {} does not exist or belongs to another customer", id);
            redirectAttributes.addFlashAttribute("errorMessage", "Booking not found.");
            return "redirect:/customer/bookings";
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (RuntimeException e) {
            log.error("Service request could not be saved for booking {}", id, e);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "The service request could not be saved. Please try again.");
        }
        return BOOKING_PAGE;
    }

    private Long getCurrentCustomerId() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findUserByUsername(username).getCustomer().getId();
    }
}
