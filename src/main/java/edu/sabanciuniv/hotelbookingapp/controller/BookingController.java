package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.domain.LoyaltyRules;
import edu.sabanciuniv.hotelbookingapp.domain.RefundPolicy;
import edu.sabanciuniv.hotelbookingapp.exception.InvalidRedemptionException;
import edu.sabanciuniv.hotelbookingapp.exception.PaymentDeclinedException;
import edu.sabanciuniv.hotelbookingapp.exception.PriceChangedException;
import edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException;
import edu.sabanciuniv.hotelbookingapp.model.dto.*;
import edu.sabanciuniv.hotelbookingapp.model.enums.FpxBank;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.model.enums.WalletProvider;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.HotelService;
import edu.sabanciuniv.hotelbookingapp.service.CustomerService;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import edu.sabanciuniv.hotelbookingapp.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Controller
@RequestMapping("/booking")
@RequiredArgsConstructor
@Slf4j
public class BookingController {

    private final HotelService hotelService;
    private final UserService userService;
    private final BookingService bookingService;
    private final PricingService pricingService;
    private final CustomerService customerService;
    private final LoyaltyService loyaltyService;
    private final RefundPolicy refundPolicy = new RefundPolicy();

    @InitBinder("bookingInitiationDTO")
    void initBinder(WebDataBinder binder) {
        // The price and the number of nights are calculated on the server, so a value sent by the browser is ignored
        binder.setAllowedFields("hotelId", "checkinDate", "checkoutDate", "roomSelections*");
    }

    @PostMapping("/initiate")
    public String initiateBooking(@ModelAttribute BookingInitiationDTO bookingInitiationDTO, HttpSession session, RedirectAttributes redirectAttributes) {
        if (bookingInitiationDTO.getCheckinDate() == null || bookingInitiationDTO.getCheckoutDate() == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please choose your dates first.");
            return "redirect:/search";
        }

        try {
            StayQuoteDTO quote = pricingService.quote(bookingInitiationDTO.getHotelId(), bookingInitiationDTO.getCheckinDate(),
                    bookingInitiationDTO.getCheckoutDate(), bookingInitiationDTO.getRoomSelections());
            if (quote.getLines().isEmpty()) {
                throw new IllegalArgumentException("Select at least one room");
            }
            bookingInitiationDTO.setDurationDays(ChronoUnit.DAYS.between(quote.getCheckinDate(), quote.getCheckoutDate()));
            setPrice(bookingInitiationDTO, quote);
        } catch (IllegalArgumentException e) {
            log.warn("Rejected a room selection: {}", e.getMessage());
            return redirectToHotelDetails(bookingInitiationDTO, e.getMessage(), redirectAttributes);
        }

        session.setAttribute("bookingInitiationDTO", bookingInitiationDTO);
        log.debug("BookingInitiationDTO set in session: {}", bookingInitiationDTO);
        return "redirect:/booking/payment";
    }

    @GetMapping("/payment")
    public String showPaymentPage(@RequestParam(defaultValue = "0") long points, Model model,
                                  RedirectAttributes redirectAttributes, HttpSession session) {
        BookingInitiationDTO bookingInitiationDTO = (BookingInitiationDTO) session.getAttribute("bookingInitiationDTO");
        log.debug("BookingInitiationDTO retrieved from session: {}", bookingInitiationDTO);

        if (bookingInitiationDTO == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Your session has expired. Please start a new search.");
            return "redirect:/search";
        }

        populatePaymentModel(model, bookingInitiationDTO, points);
        // After a redirect the chosen payment method is already there
        if (!model.containsAttribute("paymentDetails")) {
            model.addAttribute("paymentDetails", new PaymentDetailsDTO());
        }

        return "booking/payment";
    }

    @PostMapping(value = "/payment", params = "preview")
    public String previewPayment(@RequestParam(defaultValue = "0") long points,
                                 @RequestParam(defaultValue = "CREDIT_CARD") PaymentMethod paymentMethod,
                                 RedirectAttributes redirectAttributes) {
        return redirectToDiscountPreview(points, paymentMethod, redirectAttributes);
    }

    @PostMapping(value = "/payment", params = "!preview")
    public String confirmBooking(@Valid @ModelAttribute("paymentDetails") PaymentDetailsDTO paymentDetails, BindingResult result,
                                 @RequestParam(defaultValue = "0") long points,
                                 @RequestParam(defaultValue = "0") long previewedPoints,
                                 Model model, HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        BookingInitiationDTO bookingInitiationDTO = (BookingInitiationDTO) session.getAttribute("bookingInitiationDTO");
        log.debug("BookingInitiationDTO retrieved from session at the beginning of completeBooking: {}", bookingInitiationDTO);
        if (bookingInitiationDTO == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Your session has expired. Please start a new search.");
            return "redirect:/search";
        }

        if (points != previewedPoints) {
            redirectAttributes.addFlashAttribute("errorMessage", "The points selection changed. Review the updated amount before paying.");
            return redirectToDiscountPreview(points, paymentDetails.getPaymentMethod(), redirectAttributes);
        }

        if (result.hasErrors()) {
            log.warn("Validation errors occurred while completing booking");
            populatePaymentModel(model, bookingInitiationDTO, points);
            return "booking/payment";
        }

        // Requests from this session share the pending selection. Only one may complete it.
        synchronized (bookingInitiationDTO) {
            if (session.getAttribute("bookingInitiationDTO") != bookingInitiationDTO) {
                redirectAttributes.addFlashAttribute("errorMessage", "This checkout is no longer pending. Please start a new search.");
                return "redirect:/search";
            }
            return completePayment(bookingInitiationDTO, points, paymentDetails, session, redirectAttributes);
        }
    }

    // Keeps the points and the payment method, but not the payment details
    private String redirectToDiscountPreview(long points, PaymentMethod paymentMethod, RedirectAttributes redirectAttributes) {
        redirectAttributes.addAttribute("points", points);
        redirectAttributes.addFlashAttribute("paymentDetails", PaymentDetailsDTO.builder().paymentMethod(paymentMethod).build());
        return "redirect:/booking/payment";
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public String invalidPointsAmount(MethodArgumentTypeMismatchException error, RedirectAttributes redirectAttributes) {
        if (!"points".equals(error.getName()) && !"previewedPoints".equals(error.getName())) {
            throw error;
        }
        redirectAttributes.addFlashAttribute("errorMessage", "Enter a whole number of loyalty points in increments of 100.");
        return "redirect:/booking/payment";
    }

    private String completePayment(BookingInitiationDTO bookingInitiationDTO, long points, PaymentDetailsDTO paymentDetails,
                                   HttpSession session, RedirectAttributes redirectAttributes) {
        try {
            Long userId = getLoggedInUserId();
            BookingDTO bookingDTO = bookingService.confirmBooking(bookingInitiationDTO, userId, points, paymentDetails);
            session.removeAttribute("bookingInitiationDTO");
            redirectAttributes.addFlashAttribute("bookingDTO", bookingDTO);

            return "redirect:/booking/confirmation";
        } catch (PaymentDeclinedException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage()
                    + " You have not been charged. Try again or choose another payment method.");
            return redirectToDiscountPreview(points, paymentDetails.getPaymentMethod(), redirectAttributes);
        } catch (InvalidRedemptionException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/booking/payment";
        } catch (RoomsUnavailableException e) {
            // Someone else booked the rooms in the meantime
            return redirectToHotelDetails(bookingInitiationDTO, e.getMessage(), redirectAttributes);
        } catch (PriceChangedException e) {
            // Show the new price, so that the customer can confirm again
            redirectAttributes.addFlashAttribute("errorMessage", "The price has changed from "
                    + formatPrice(bookingInitiationDTO.getTotalPrice()) + " to " + formatPrice(e.getNewQuote().getTotal())
                    + ". You have not been charged. Please check the new price and confirm again.");
            setPrice(bookingInitiationDTO, e.getNewQuote());
            session.setAttribute("bookingInitiationDTO", bookingInitiationDTO);
            return "redirect:/booking/payment";
        } catch (Exception e) {
            log.error("An error occurred while completing the booking", e);
            redirectAttributes.addFlashAttribute("errorMessage", "An unexpected error occurred. Please try again later.");
            return "redirect:/booking/payment";
        }
    }

    private void populatePaymentModel(Model model, BookingInitiationDTO selection, long requestedPoints) {
        Long customerId = customerService.findByUserId(getLoggedInUserId())
                .orElseThrow(() -> new IllegalStateException("Customer account was not found.")).getId();
        LoyaltySummary loyalty = loyaltyService.getSummary(customerId);
        BigDecimal total = selection.getTotalPrice();
        long points = requestedPoints;
        BigDecimal discount = BigDecimal.ZERO;
        try {
            discount = loyaltyService.previewDiscount(customerId, points, total);
        } catch (InvalidRedemptionException e) {
            model.addAttribute("errorMessage", e.getMessage());
            points = 0;
        }
        model.addAttribute("bookingInitiationDTO", selection);
        model.addAttribute("paymentMethods", PaymentMethod.values());
        model.addAttribute("fpxBanks", FpxBank.values());
        model.addAttribute("walletProviders", WalletProvider.values());
        model.addAttribute("hotelDTO", hotelService.findHotelDtoById(selection.getHotelId()));
        model.addAttribute("loyaltyBalance", loyalty.balance());
        model.addAttribute("maxRedeemablePoints", LoyaltyRules.maxRedeemablePoints(loyalty.balance(), total));
        model.addAttribute("selectedPoints", points);
        model.addAttribute("loyaltyDiscount", discount);
        model.addAttribute("amountPayable", total.subtract(discount));
        model.addAttribute("freeCancellation", refundPolicy.isFree(selection.getCheckinDate(), LocalDate.now()));
        model.addAttribute("lastFreeDay", refundPolicy.lastFreeDay(selection.getCheckinDate()));
    }

    @GetMapping("/confirmation")
    public String showConfirmationPage(Model model, RedirectAttributes redirectAttributes) {
        // Attempt to retrieve the bookingDTO from flash attributes
        BookingDTO bookingDTO = (BookingDTO) model.asMap().get("bookingDTO");

        if (bookingDTO == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Your session has expired or the booking process was not completed properly. Please start a new search.");
            return "redirect:/search";
        }

        LocalDate checkinDate = bookingDTO.getCheckinDate();
        LocalDate checkoutDate = bookingDTO.getCheckoutDate();
        long durationDays = ChronoUnit.DAYS.between(checkinDate, checkoutDate);

        model.addAttribute("days", durationDays);
        model.addAttribute("bookingDTO", bookingDTO);

        return "booking/confirmation";
    }

    private void setPrice(BookingInitiationDTO bookingInitiationDTO, StayQuoteDTO quote) {
        bookingInitiationDTO.setTotalPrice(quote.getTotal());
        bookingInitiationDTO.setNightPrices(quote.getLines());
    }

    private String redirectToHotelDetails(BookingInitiationDTO bookingInitiationDTO, String errorMessage, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage", errorMessage);
        redirectAttributes.addAttribute("checkinDate", bookingInitiationDTO.getCheckinDate().toString());
        redirectAttributes.addAttribute("checkoutDate", bookingInitiationDTO.getCheckoutDate().toString());
        return "redirect:/hotel-details/" + bookingInitiationDTO.getHotelId();
    }

    private String formatPrice(BigDecimal price) {
        return String.format(Locale.US, "$ %,.2f", price);
    }

    private Long getLoggedInUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();
        UserDTO userDTO = userService.findUserDTOByUsername(username);
        log.info("Fetched logged in user ID: {}", userDTO.getId());
        return userDTO.getId();
    }

    

}
