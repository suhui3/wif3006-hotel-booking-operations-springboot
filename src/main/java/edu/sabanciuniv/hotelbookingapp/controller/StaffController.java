package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.service.HotelService;
import edu.sabanciuniv.hotelbookingapp.service.StaffService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.security.Principal;

/**
 * The landing page of Hotel Staff.
 */
@Controller
@RequestMapping("/staff")
@RequiredArgsConstructor
@Slf4j
public class StaffController {

    private final StaffService staffService;
    private final HotelService hotelService;
    private final UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        Long userId = userService.findUserByUsername(principal.getName()).getId();
        try {
            Long hotelId = staffService.findHotelIdByUserId(userId);
            model.addAttribute("hotelName", hotelService.findHotelDtoById(hotelId).getName());
        } catch (EntityNotFoundException e) {
            log.warn("Staff user ID {} has no hotel", userId);
            model.addAttribute("errorMessage", "Your account is not assigned to a hotel. Please contact the administrator.");
        }
        return "staff/dashboard";
    }

}
