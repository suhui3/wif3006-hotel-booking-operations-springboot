package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.service.AvailabilityService;
import edu.sabanciuniv.hotelbookingapp.service.HotelService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.DateTimeException;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;

/**
 * UC-06 for the Hotel Manager: monthly availability and the numbered rooms of one hotel.
 */
@Controller
@RequestMapping("/manager/hotels/{hotelId}/rooms")
@RequiredArgsConstructor
@Slf4j
public class RoomInventoryController {

    private final AvailabilityService availabilityService;
    private final RoomUnitService roomUnitService;
    private final HotelService hotelService;
    private final UserService userService;

    @GetMapping
    public String showRooms(@PathVariable Long hotelId, @RequestParam(required = false) String month,
                            Principal principal, Model model, RedirectAttributes redirectAttributes) {
        try {
            YearMonth selectedMonth = month == null ? YearMonth.now() : YearMonth.parse(month);
            Long managerId = getManagerId(principal);

            model.addAttribute("availability", availabilityService.monthlyAvailability(hotelId, managerId, selectedMonth));
            model.addAttribute("hotel", hotelService.findHotelByIdAndManagerId(hotelId, managerId));
            model.addAttribute("units", roomUnitService.findUnits(hotelId));
            model.addAttribute("roomTypes", RoomType.values());
            return "hotelmanager/rooms";
        } catch (DateTimeException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Enter the month as YYYY-MM, for example 2027-01");
            return "redirect:/manager/hotels/{hotelId}/rooms";
        } catch (EntityNotFoundException e) {
            return redirectToHotels(hotelId, redirectAttributes);
        }
    }

    @PostMapping
    public String addRooms(@PathVariable Long hotelId, @RequestParam RoomType roomType, @RequestParam String roomNumbers,
                           Principal principal, RedirectAttributes redirectAttributes) {
        try {
            List<String> numbers = Arrays.stream(roomNumbers.split("[,\\s]+")).filter(number -> !number.isEmpty()).toList();
            List<RoomUnitDTO> added = roomUnitService.addUnits(hotelId, getManagerId(principal), roomType, numbers);
            redirectAttributes.addFlashAttribute("message",
                    added.size() + " " + roomType.getDisplayName() + " room(s) added");
        } catch (IllegalArgumentException e) {
            // Keep what was typed, so the manager can correct it
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            redirectAttributes.addFlashAttribute("typedRoomType", roomType);
            redirectAttributes.addFlashAttribute("typedRoomNumbers", roomNumbers);
        } catch (EntityNotFoundException e) {
            return redirectToHotels(hotelId, redirectAttributes);
        }
        return "redirect:/manager/hotels/{hotelId}/rooms";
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
