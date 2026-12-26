package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelDTO;
import edu.sabanciuniv.hotelbookingapp.service.HotelService;
import edu.sabanciuniv.hotelbookingapp.service.OccupancyReportService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.DateTimeException;
import java.time.YearMonth;
import java.util.List;

/**
 * UC-10 for the Hotel Manager: the monthly occupancy report of one of their hotels.
 */
@Controller
@RequestMapping("/manager/reports")
@RequiredArgsConstructor
@Slf4j
public class OccupancyReportController {

    private final OccupancyReportService occupancyReportService;
    private final HotelService hotelService;
    private final UserService userService;

    /**
     * Without a selection it shows the manager's first hotel and the current month.
     */
    @GetMapping
    public String showReport(@RequestParam(required = false) Long hotelId, @RequestParam(required = false) String month,
                             Principal principal, Model model, RedirectAttributes redirectAttributes) {
        Long managerId = userService.findUserByUsername(principal.getName()).getHotelManager().getId();
        List<HotelDTO> hotels = hotelService.findAllHotelDtosByManagerId(managerId);
        model.addAttribute("hotels", hotels);
        if (hotels.isEmpty()) {
            return "hotelmanager/reports";
        }

        try {
            YearMonth currentMonth = YearMonth.now();
            model.addAttribute("currentMonth", currentMonth);
            model.addAttribute("report", occupancyReportService.monthlyReport(managerId,
                    hotelId == null ? hotels.get(0).getId() : hotelId,
                    month == null ? currentMonth : YearMonth.parse(month)));
            return "hotelmanager/reports";
        } catch (DateTimeException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Enter the month as YYYY-MM, for example 2027-01");
            if (hotelId != null) {
                redirectAttributes.addAttribute("hotelId", hotelId);
            }
        } catch (EntityNotFoundException e) {
            log.warn("Hotel ID {} does not exist or belongs to another manager", hotelId);
            redirectAttributes.addFlashAttribute("errorMessage", "Hotel not found");
        }
        return "redirect:/manager/reports";
    }

}
