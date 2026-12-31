package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.exception.BillGenerationException;
import edu.sabanciuniv.hotelbookingapp.model.dto.CheckOutResultDTO;
import edu.sabanciuniv.hotelbookingapp.service.FrontDeskService;
import edu.sabanciuniv.hotelbookingapp.service.StaffService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedRuntimeException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.TransactionException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

/**
 * UC-16 to UC-18 for Hotel Staff: arrivals and departures, check-in and check-out.
 */
@Controller
@RequestMapping("/staff/front-desk")
@RequiredArgsConstructor
@Slf4j
public class FrontDeskController {

    private static final String BOOKING_PAGE = "redirect:/staff/front-desk/bookings/{bookingId}";

    private final FrontDeskService frontDeskService;
    private final StaffService staffService;
    private final UserService userService;

    /**
     * Without a date it shows today.
     */
    @GetMapping
    public String showFrontDesk(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                Principal principal, Model model) {
        LocalDate today = LocalDate.now();
        LocalDate selectedDate = date == null ? today : date;
        model.addAttribute("today", today);
        model.addAttribute("selectedDate", selectedDate);
        try {
            model.addAttribute("frontDesk", frontDeskService.arrivalsAndDepartures(getHotelId(principal), selectedDate));
        } catch (EntityNotFoundException e) {
            // The dashboard tells staff that they have no hotel
            return "redirect:/staff/dashboard";
        } catch (DataAccessException e) {
            log.error("The arrivals and departures could not be loaded", e);
            model.addAttribute("errorMessage", "The bookings could not be loaded. Please reload the page.");
        }
        return "staff/front-desk";
    }

    @GetMapping("/bookings/{bookingId}")
    public String showBooking(@PathVariable Long bookingId, Principal principal, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("details", frontDeskService.findBooking(getHotelId(principal), bookingId));
            return "staff/booking";
        } catch (EntityNotFoundException e) {
            return redirectToFrontDesk(bookingId, redirectAttributes);
        }
    }

    @PostMapping("/bookings/{bookingId}/check-in")
    public String checkIn(@PathVariable Long bookingId, @RequestParam(required = false) List<Long> unitIds,
                          @RequestParam(defaultValue = "false") boolean identityChecked,
                          Principal principal, RedirectAttributes redirectAttributes) {
        if (!identityChecked) {
            redirectAttributes.addFlashAttribute("errorMessage", "Check the guest's identity before the check-in");
            return BOOKING_PAGE;
        }
        try {
            List<String> roomNumbers = frontDeskService.checkIn(getHotelId(principal), bookingId, getUserId(principal), unitIds);
            redirectAttributes.addFlashAttribute("message", "The guest is checked in. Room: " + String.join(", ", roomNumbers));
        } catch (IllegalStateException | IllegalArgumentException e) {
            log.warn("Booking ID {} was not checked in: {}", bookingId, e.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (EntityNotFoundException e) {
            return redirectToFrontDesk(bookingId, redirectAttributes);
        } catch (DataAccessException | TransactionException e) {
            addSaveError(bookingId, e, redirectAttributes);
        }
        return BOOKING_PAGE;
    }

    @PostMapping("/bookings/{bookingId}/check-out")
    public String checkOut(@PathVariable Long bookingId, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            CheckOutResultDTO result = frontDeskService.checkOut(getHotelId(principal), bookingId, getUserId(principal));
            String nights = result.getNightsStayed() == null ? "" : " after " + result.getNightsStayed() + " night(s)";
            String message = "The guest is checked out" + nights + ". Now Dirty: room "
                    + String.join(", ", result.getRoomNumbers()) + ".";
            if (result.getPointsEarned() == null) {
                String reason = result.getNightsStayed() == null ? " because the check-in time was not recorded" : "";
                redirectAttributes.addFlashAttribute("warningMessage",
                        "The loyalty points could not be added" + reason + ". The check-out itself is complete.");
            } else {
                message += " Loyalty points earned: " + result.getPointsEarned() + ".";
            }
            redirectAttributes.addFlashAttribute("message", message);
        } catch (IllegalStateException | BillGenerationException e) {
            log.warn("Booking ID {} was not checked out: {}", bookingId, e.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (EntityNotFoundException e) {
            return redirectToFrontDesk(bookingId, redirectAttributes);
        } catch (DataAccessException | TransactionException e) {
            addSaveError(bookingId, e, redirectAttributes);
        }
        return BOOKING_PAGE;
    }

    private void addSaveError(Long bookingId, NestedRuntimeException e, RedirectAttributes redirectAttributes) {
        log.error("Booking ID {} could not be saved", bookingId, e);
        redirectAttributes.addFlashAttribute("errorMessage", e instanceof OptimisticLockingFailureException
                ? "Someone else has just changed this booking. Check it and try again."
                : "The booking could not be saved. Please try again.");
    }

    // Also used if staff have no hotel: the front desk then sends them on to the dashboard
    private String redirectToFrontDesk(Long bookingId, RedirectAttributes redirectAttributes) {
        log.warn("Booking ID {} does not exist or belongs to another hotel", bookingId);
        redirectAttributes.addFlashAttribute("errorMessage", "This booking was not found at your hotel");
        return "redirect:/staff/front-desk";
    }

    private Long getHotelId(Principal principal) {
        return staffService.findHotelIdByUserId(getUserId(principal));
    }

    private Long getUserId(Principal principal) {
        return userService.findUserByUsername(principal.getName()).getId();
    }

}
