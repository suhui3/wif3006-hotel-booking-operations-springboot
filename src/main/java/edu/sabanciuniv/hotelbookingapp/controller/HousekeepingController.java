package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.service.HousekeepingService;
import edu.sabanciuniv.hotelbookingapp.service.StaffService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/**
 * UC-19 and UC-20 for Hotel Staff: the room status board and marking rooms as cleaned.
 */
@Controller
@RequestMapping("/staff/rooms")
@RequiredArgsConstructor
@Slf4j
public class HousekeepingController {

    private final HousekeepingService housekeepingService;
    private final StaffService staffService;
    private final UserService userService;

    @GetMapping
    public String showBoard(@RequestParam(required = false) RoomStatus status,
                            @RequestParam(required = false) RoomType roomType,
                            Principal principal, Model model) {
        model.addAttribute("statuses", RoomStatus.values());
        model.addAttribute("roomTypes", RoomType.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedRoomType", roomType);
        try {
            model.addAttribute("board", housekeepingService.board(getHotelId(principal), status, roomType));
        } catch (EntityNotFoundException e) {
            // The dashboard tells staff that they have no hotel
            return "redirect:/staff/dashboard";
        } catch (DataAccessException e) {
            log.error("The room status board could not be loaded", e);
            model.addAttribute("errorMessage", "The rooms could not be loaded. Please reload the page.");
        }
        return "staff/rooms";
    }

    @PostMapping("/{unitId}/clean")
    public String markClean(@PathVariable Long unitId,
                            @RequestParam(required = false) RoomStatus status,
                            @RequestParam(required = false) RoomType roomType,
                            Principal principal, RedirectAttributes redirectAttributes) {
        try {
            String roomNumber = housekeepingService.markClean(getHotelId(principal), unitId);
            redirectAttributes.addFlashAttribute("message", "Room " + roomNumber + " is now Clean");
        } catch (IllegalArgumentException e) {
            log.warn("Room unit ID {} was not marked as cleaned: {}", unitId, e.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (EntityNotFoundException e) {
            return "redirect:/staff/dashboard";
        } catch (DataAccessException e) {
            log.error("Room unit ID {} could not be saved", unitId, e);
            redirectAttributes.addFlashAttribute("errorMessage", "The room could not be saved. Please try again.");
        }

        // Keep the filter
        if (status != null) {
            redirectAttributes.addAttribute("status", status.name());
        }
        if (roomType != null) {
            redirectAttributes.addAttribute("roomType", roomType.name());
        }
        return "redirect:/staff/rooms";
    }

    private Long getHotelId(Principal principal) {
        return staffService.findHotelIdByUserId(userService.findUserByUsername(principal.getName()).getId());
    }

}
