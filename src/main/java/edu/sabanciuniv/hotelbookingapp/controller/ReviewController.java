package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.service.ReviewService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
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
public class ReviewController {

    private static final String BOOKING_PAGE = "redirect:/customer/bookings/{id}";

    private final ReviewService reviewService;
    private final UserService userService;

    @PostMapping("/{id}/review")
    public String submitReview(
            @PathVariable Long id,
            @Valid @ModelAttribute("reviewSubmissionDTO") ReviewSubmissionDTO reviewSubmissionDTO,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    bindingResult.getFieldError() == null
                            ? "The review could not be submitted."
                            : bindingResult.getFieldError().getDefaultMessage());
            return BOOKING_PAGE;
        }

        try {
            reviewService.submitReview(id, getCurrentCustomerId(), reviewSubmissionDTO);
            redirectAttributes.addFlashAttribute("successMessage", "Thank you. Your review has been submitted.");
        } catch (DataIntegrityViolationException e) {
            log.warn("A review was already submitted concurrently for booking {}", id);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "A review has already been submitted for this booking.");
        } catch (EntityNotFoundException e) {
            log.warn("Booking ID {} does not exist or belongs to another customer", id);
            redirectAttributes.addFlashAttribute("errorMessage", "Booking not found.");
            return "redirect:/customer/bookings";
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (RuntimeException e) {
            log.error("Review could not be saved for booking {}", id, e);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "The review could not be saved. Please try again.");
        }
        return BOOKING_PAGE;
    }

    private Long getCurrentCustomerId() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findUserByUsername(username).getCustomer().getId();
    }
}
