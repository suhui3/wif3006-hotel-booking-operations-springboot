package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.exception.InvalidPricingException;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.service.HotelService;
import edu.sabanciuniv.hotelbookingapp.service.PricingSettingsService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * UC-07 for the Hotel Manager: the pricing rules of one hotel.
 */
@Controller
@RequestMapping("/manager/hotels/{hotelId}/pricing")
@RequiredArgsConstructor
@Slf4j
public class PricingController {

    private final PricingSettingsService pricingSettingsService;
    private final HotelService hotelService;
    private final UserService userService;

    @InitBinder("pricing")
    void initBinder(WebDataBinder binder) {
        // Shown on the page, but not editable
        binder.setDisallowedFields("longStayMinNights");
    }

    @GetMapping
    public String showSettings(@PathVariable Long hotelId, Principal principal, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("hotel", hotelService.findHotelByIdAndManagerId(hotelId, getManagerId(principal)));
            model.addAttribute("pricing", pricingSettingsService.findSettings(hotelId));
            return "hotelmanager/pricing";
        } catch (EntityNotFoundException e) {
            return redirectToHotels(hotelId, redirectAttributes);
        }
    }

    @PostMapping
    public String saveSettings(@PathVariable Long hotelId, @ModelAttribute("pricing") PricingSettingsDTO pricing, BindingResult result,
                               Principal principal, Model model, RedirectAttributes redirectAttributes) {
        try {
            Long managerId = getManagerId(principal);
            model.addAttribute("hotel", hotelService.findHotelByIdAndManagerId(hotelId, managerId));
            if (!result.hasErrors()) {
                pricingSettingsService.saveSettings(hotelId, managerId, pricing);
                redirectAttributes.addFlashAttribute("message", "Pricing rules saved");
                return "redirect:/manager/hotels/{hotelId}/pricing";
            }
        } catch (InvalidPricingException e) {
            e.getFieldErrors().forEach((field, message) -> result.rejectValue(field, "pricing.invalid", message));
        } catch (EntityNotFoundException e) {
            return redirectToHotels(hotelId, redirectAttributes);
        }
        // Show the page again with the errors. The form does not send the long-stay minimum.
        pricing.setLongStayMinNights(pricingSettingsService.findSettings(hotelId).getLongStayMinNights());
        return "hotelmanager/pricing";
    }

    private String redirectToHotels(Long hotelId, RedirectAttributes redirectAttributes) {
        log.warn("Hotel ID {} does not exist or belongs to another manager", hotelId);
        redirectAttributes.addFlashAttribute("errorMessage", "Hotel not found");
        return "redirect:/manager/hotels";
    }

    private Long getManagerId(Principal principal) {
        return userService.findUserByUsername(principal.getName()).getHotelManager().getId();
    }

}
