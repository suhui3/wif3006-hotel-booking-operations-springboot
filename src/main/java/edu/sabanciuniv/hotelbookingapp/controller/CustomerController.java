package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.CancellationDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Controller
@RequestMapping("/customer")
@RequiredArgsConstructor
@Slf4j
public class CustomerController {

    private static final String BOOKING_PAGE = "redirect:/customer/bookings/{id}";

    private final UserService userService;
    private final BookingService bookingService;

    @GetMapping("/dashboard")
    public String dashboard() {
        return "customer/dashboard";
    }

    @GetMapping("/bookings")
    public String listBookings(Model model, RedirectAttributes redirectAttributes) {
        try {
            Long customerId = getCurrentCustomerId();
            List<BookingDTO> bookingDTOs = bookingService.findBookingsByCustomerId(customerId);
            model.addAttribute("bookings", bookingDTOs);
            return "customer/bookings";
        } catch (EntityNotFoundException e) {
            log.error("No customer found with the provided ID", e);
            redirectAttributes.addFlashAttribute("errorMessage", "Customer not found. Please log in again.");
            return "redirect:/login";
        } catch (Exception e) {
            log.error("An error occurred while listing bookings", e);
            redirectAttributes.addFlashAttribute("errorMessage", "An unexpected error occurred. Please try again later.");
            return "redirect:/";
        }
    }

    @GetMapping("/bookings/{id}")
    public String viewBookingDetails(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            Long customerId = getCurrentCustomerId();
            BookingDTO bookingDTO = bookingService.findBookingByIdAndCustomerId(id, customerId);
            model.addAttribute("bookingDTO", bookingDTO);

            LocalDate checkinDate = bookingDTO.getCheckinDate();
            LocalDate checkoutDate = bookingDTO.getCheckoutDate();
            long durationDays = ChronoUnit.DAYS.between(checkinDate, checkoutDate);
            model.addAttribute("days", durationDays);

            return "customer/bookings-details";
        } catch (EntityNotFoundException e) {
            log.error("No booking found with the provided ID", e);
            redirectAttributes.addFlashAttribute("errorMessage", "Booking not found. Please try again later.");
            return "redirect:/customer/bookings";
        } catch (Exception e) {
            log.error("An error occurred while displaying booking details", e);
            redirectAttributes.addFlashAttribute("errorMessage", "An unexpected error occurred. Please try again later.");
            return "redirect:/";
        }
    }

    /**
     * Shows the refund before the customer confirms the cancellation (UC-13).
     */
    @GetMapping("/bookings/{id}/cancel")
    public String showCancellation(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("cancellation", bookingService.previewCancellation(id, getCurrentUserId()));
            return "customer/cancel-booking";
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return redirectToBookingDetails(id);
        } catch (EntityNotFoundException e) {
            return redirectToBookings(id, redirectAttributes);
        }
    }

    @PostMapping("/bookings/{id}/cancel")
    public String cancelBooking(
        @PathVariable Long id,
        @RequestParam(required = false) BigDecimal expectedRefund,
        RedirectAttributes redirectAttributes
    ){
        Long actorUserId = getCurrentUserId();
        try {
            if (expectedRefund != null) {
                CancellationDTO preview = bookingService.previewCancellation(id, actorUserId);
                BigDecimal currentRefund = preview.refundAmount() != null ? preview.refundAmount() : BigDecimal.ZERO;
                if (currentRefund.compareTo(expectedRefund) != 0) {
                    redirectAttributes.addFlashAttribute(
                            "errorMessage",
                            "The refund has changed since you opened the page. Check it and confirm again."
                    );
                    return redirectToBookingDetails(id);
                }
            }

            BookingDTO booking = bookingService.changeStatus(id, BookingStatus.CANCELLED, actorUserId);
            BigDecimal refundAmount = booking.getRefundAmount();
            boolean hasRefund = refundAmount != null && refundAmount.signum() > 0;
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Your booking is cancelled. " + (hasRefund ? "The refund is recorded." : "No refund applies.")
            );
            return redirectToBookingDetails(id);
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return redirectToBookingDetails(id);
        } catch (EntityNotFoundException e) {
            return redirectToBookings(id, redirectAttributes);
        } catch (OptimisticLockingFailureException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Someone else has just changed this booking. Check it and try again."
            );
            return redirectToBookingDetails(id);
        } catch (Exception e) {
            log.error("Booking ID {} could not be cancelled", id, e);
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "The booking could not be cancelled, so nothing has changed. Please try again."
            );
            return redirectToBookingDetails(id);
        }
    }

    private String redirectToBookingDetails(Long bookingId) {
        return "redirect:/customer/bookings/" + bookingId;
    }

    private String redirectToBookings(Long bookingId, RedirectAttributes redirectAttributes) {
        log.warn("Booking ID {} does not exist or belongs to another customer", bookingId);
        redirectAttributes.addFlashAttribute("errorMessage", "Booking not found.");
        return "redirect:/customer/bookings";
    }
    

    private Long getCurrentUserId() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findUserByUsername(username).getId();
    }

    private Long getCurrentCustomerId() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findUserByUsername(username).getCustomer().getId();
    }

}