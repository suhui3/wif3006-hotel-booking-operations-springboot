package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.service.HotelService;
import edu.sabanciuniv.hotelbookingapp.service.UpgradeService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

/**
 * Offers a customer an upgrade when the requested room type is sold out. "Accept" on the page posts the upgrade type
 * to /booking/initiate, so the price and the rooms are checked there like in any other booking.
 */
@Controller
@RequiredArgsConstructor
@Slf4j
public class UpgradeController {

    private final UpgradeService upgradeService;
    private final HotelService hotelService;

    @GetMapping("/hotel-details/{hotelId}/upgrade")
    public String showUpgrade(@PathVariable Long hotelId, @RequestParam RoomType roomType, @RequestParam int quantity,
                              @RequestParam @DateTimeFormat(iso = DATE) LocalDate checkinDate,
                              @RequestParam @DateTimeFormat(iso = DATE) LocalDate checkoutDate,
                              Model model, RedirectAttributes redirectAttributes) {
        if (checkinDate.isBefore(LocalDate.now()) || !checkoutDate.isAfter(checkinDate)) {
            redirectAttributes.addFlashAttribute("errorMessage", "These dates cannot be booked. Please choose other dates.");
            return "redirect:/search";
        }

        try {
            model.addAttribute("hotel", hotelService.findHotelDtoById(hotelId));
            model.addAttribute("suggestion",
                    upgradeService.suggest(hotelId, roomType, quantity, checkinDate, checkoutDate).orElse(null));
        } catch (EntityNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "The selected hotel is no longer available. Please start a new search.");
            return "redirect:/search";
        } catch (IllegalArgumentException e) {
            log.warn("No upgrade search for hotel ID {}: {}", hotelId, e.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            redirectAttributes.addAttribute("checkinDate", checkinDate.toString());
            redirectAttributes.addAttribute("checkoutDate", checkoutDate.toString());
            return "redirect:/hotel-details/" + hotelId;
        }

        model.addAttribute("roomType", roomType);
        model.addAttribute("quantity", quantity);
        model.addAttribute("checkinDate", checkinDate);
        model.addAttribute("checkoutDate", checkoutDate);
        return "hotelsearch/upgrade";
    }

    // A link that was typed or changed by hand
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public String handleInvalidLink(Exception e, RedirectAttributes redirectAttributes) {
        log.warn("Invalid upgrade link: {}", e.getMessage());
        redirectAttributes.addFlashAttribute("errorMessage", "This link is not valid. Please use the search form.");
        return "redirect:/search";
    }

}
