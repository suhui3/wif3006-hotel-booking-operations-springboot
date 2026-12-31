package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.service.ServiceRequestService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/staff/service-requests")
@RequiredArgsConstructor
@Slf4j
public class StaffServiceRequestController {

    private final ServiceRequestService serviceRequestService;
    private final UserService userService;

    @GetMapping
    public String listRequests(Model model, RedirectAttributes redirectAttributes) {
        try {
            Long staffUserId = getCurrentUserId();
            List<ServiceRequestDTO> requests = serviceRequestService.findByStaffHotel(staffUserId);
            model.addAttribute("serviceRequests", requests);
            model.addAttribute("statuses", List.of(
                    ServiceRequestStatus.IN_PROGRESS,
                    ServiceRequestStatus.RESOLVED));
            return "staff/service-requests";
        } catch (RuntimeException e) {
            log.error("Could not load staff service requests", e);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Service requests could not be loaded.");
            return "redirect:/staff/dashboard";
        }
    }

    @PostMapping("/{id}/status")
    public String updateStatus(
            @PathVariable Long id,
            @RequestParam ServiceRequestStatus status,
            RedirectAttributes redirectAttributes) {
        try {
            serviceRequestService.updateStatus(id, getCurrentUserId(), status);
            redirectAttributes.addFlashAttribute("successMessage",
                    "The service request status was updated.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (RuntimeException e) {
            log.error("Could not update service request {}", id, e);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "The service request could not be updated.");
        }
        return "redirect:/staff/service-requests";
    }

    private Long getCurrentUserId() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findUserByUsername(username).getId();
    }
}
