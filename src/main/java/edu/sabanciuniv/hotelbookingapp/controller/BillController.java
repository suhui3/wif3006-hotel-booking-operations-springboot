package edu.sabanciuniv.hotelbookingapp.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.Authentication;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.BillDTO;
import edu.sabanciuniv.hotelbookingapp.service.BillService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class BillController {
    private final BillService billService;

    @GetMapping("customer/bookings/{bookingId}/bill")
    public String viewCustomerBill(
        @PathVariable Long bookingId,
        Authentication authentication,
        Model model,
        RedirectAttributes redirectAttributes
    ){
        try{
            BillDTO billDTO = billService.generateBill(bookingId, authentication.getName(), false);
            model.addAttribute("bill", billDTO);
            return "customer/bill";
        }catch(EntityNotFoundException | SecurityException error){
            System.out.println("Bill error: " + error.getClass().getSimpleName() + " - " + error.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", error.getMessage());
            return "redirect:/customer/bookings";
        }
    }

    @GetMapping("/manager/bookings/{bookingId}/bill")
    public String viewManagerBill(
        @PathVariable Long bookingId,
        Authentication authentication,
        Model model,
        RedirectAttributes redirectAttributes
    ){
        try {
            BillDTO bill = billService.generateBill(bookingId, authentication.getName(), true);
            model.addAttribute("bill", bill);
            return "hotelmanager/bill";
        } catch (EntityNotFoundException | SecurityException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/manager/bookings";
        }
    }
}
