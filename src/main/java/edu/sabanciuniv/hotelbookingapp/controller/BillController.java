package edu.sabanciuniv.hotelbookingapp.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.Authentication;
import edu.sabanciuniv.hotelbookingapp.exception.BillGenerationException;
import edu.sabanciuniv.hotelbookingapp.model.dto.BillDTO;
import edu.sabanciuniv.hotelbookingapp.service.BillService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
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
            model.addAttribute("backUrl", "/customer/bookings");
            return "bill";
        }catch(EntityNotFoundException | SecurityException error){
            log.warn("The bill of booking ID {} was not shown: {}", bookingId, error.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", error.getMessage());
            return "redirect:/customer/bookings";
        }catch(BillGenerationException error){
            return showBillError(bookingId, error, "/customer/bookings", model);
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
            model.addAttribute("backUrl", "/manager/bookings");
            return "bill";
        } catch (EntityNotFoundException | SecurityException e) {
            log.warn("The bill of booking ID {} was not shown: {}", bookingId, e.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/manager/bookings";
        } catch (BillGenerationException e) {
            return showBillError(bookingId, e, "/manager/bookings", model);
        }
    }

    // E3.1: not a redirect to the bookings, because those pages need the payment too
    private String showBillError(Long bookingId, BillGenerationException error, String backUrl, Model model) {
        log.error("The bill of booking ID {} could not be generated: {}", bookingId, error.getMessage());
        model.addAttribute("errorMessage", error.getMessage());
        model.addAttribute("backUrl", backUrl);
        return "bill-error";
    }
}
