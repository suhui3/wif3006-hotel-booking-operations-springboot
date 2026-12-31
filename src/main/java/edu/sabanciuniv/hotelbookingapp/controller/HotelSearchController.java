package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelSearchCriteria;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelSearchDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewPageDTO;
import edu.sabanciuniv.hotelbookingapp.service.HotelSearchService;
import edu.sabanciuniv.hotelbookingapp.service.ReviewService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

@Controller
@RequiredArgsConstructor
@Slf4j
public class HotelSearchController {

    private static final List<String> SORT_OPTIONS = List.of("price-low", "price-high", "rating", "recommended");

    private final HotelSearchService hotelSearchService;
    private final ReviewService reviewService;

    @GetMapping("/search")
    public String showSearchForm(@ModelAttribute("hotelSearchDTO") HotelSearchDTO hotelSearchDTO) {
        return "hotelsearch/search";
    }


    @PostMapping("/search")
    public String findAvailableHotelsByCityAndDate(@Valid @ModelAttribute("hotelSearchDTO") HotelSearchDTO hotelSearchDTO, BindingResult result) {
        if (result.hasErrors()) {
            return "hotelsearch/search";
        }
        try {
            validateCheckinAndCheckoutDates(hotelSearchDTO.getCheckinDate(), hotelSearchDTO.getCheckoutDate());
        } catch (IllegalArgumentException e) {
            result.rejectValue("checkoutDate", null, e.getMessage());
            return "hotelsearch/search";
        }

        // Redirect to a new GET endpoint with parameters for data fetching. Allows page refreshing
        return String.format("redirect:/search-results?city=%s&checkinDate=%s&checkoutDate=%s", hotelSearchDTO.getCity(), hotelSearchDTO.getCheckinDate(), hotelSearchDTO.getCheckoutDate());
    }

    @GetMapping("/search-results")
    public String showSearchResults(
            @RequestParam String city,
            @RequestParam String checkinDate,
            @RequestParam String checkoutDate,
            @ModelAttribute("criteria") HotelSearchCriteria criteria,
            BindingResult criteriaErrors,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            LocalDate parsedCheckinDate = LocalDate.parse(checkinDate);
            LocalDate parsedCheckoutDate = LocalDate.parse(checkoutDate);
            validateCheckinAndCheckoutDates(parsedCheckinDate, parsedCheckoutDate);

            model.addAttribute("city", city);
            model.addAttribute("days", ChronoUnit.DAYS.between(parsedCheckinDate, parsedCheckoutDate));
            model.addAttribute("checkinDate", checkinDate);
            model.addAttribute("checkoutDate", checkoutDate);

            // The form sends an empty value for the default order
            criteria.setSort(criteria.getSort() == null || criteria.getSort().isBlank()
                    ? null : criteria.getSort().toLowerCase(Locale.ROOT));
            String problem = criteriaErrors.hasErrors()
                    ? "Enter the prices and the rating as numbers." : findCriteriaProblem(criteria);
            if (problem != null) {
                // E6.1: the page keeps the search, so that the customer can correct the filters
                model.addAttribute("errorMessage", problem);
                return "hotelsearch/search-results";
            }
            addHotels(city, parsedCheckinDate, parsedCheckoutDate, criteria, model);
        } catch (DateTimeParseException e) {
            log.error("Invalid date format provided for URL search", e);
            redirectAttributes.addFlashAttribute("errorMessage", "Invalid date format. Please use the search form.");
            return "redirect:/search";
        } catch (IllegalArgumentException e) {
            log.error("Invalid arguments provided for URL search", e);
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/search";
        }

        return "hotelsearch/search-results";
    }

    private void addHotels(String city, LocalDate checkinDate, LocalDate checkoutDate, HotelSearchCriteria criteria, Model model) {
        log.info("Searching hotels for city {} between dates {} and {}", city, checkinDate, checkoutDate);
        boolean useRecommendedRanking = "recommended".equals(criteria.getSort());
        try {
            List<HotelAvailabilityDTO> hotels = hotelSearchService.findAvailableHotelsByCityAndDate(
                    city, checkinDate, checkoutDate, useRecommendedRanking, criteria);
            model.addAttribute("hotels", hotels);
            model.addAttribute("noHotelsFound", hotels.isEmpty());
            model.addAttribute("recommendedUnavailable",
                    useRecommendedRanking && hotels.stream()
                            .anyMatch(hotel -> hotel.getWeightedRecommendedScore() == null));
        } catch (RuntimeException e) {
            // E2.1 and E6.2: the page keeps the search, so that the customer can try again
            log.error("An error occurred while searching for hotels", e);
            model.addAttribute("errorMessage", "The hotels could not be loaded. Please try again.");
        }
    }

    @GetMapping("/hotel-details/{id}")
    public String showHotelDetails(@PathVariable Long id, @RequestParam String checkinDate, @RequestParam String checkoutDate,
                                   @RequestParam(defaultValue = "1") int reviewPage, Model model, RedirectAttributes redirectAttributes) {
        try {
            LocalDate parsedCheckinDate = LocalDate.parse(checkinDate);
            LocalDate parsedCheckoutDate = LocalDate.parse(checkoutDate);

            validateCheckinAndCheckoutDates(parsedCheckinDate, parsedCheckoutDate);

            HotelAvailabilityDTO hotelAvailabilityDTO = hotelSearchService.findAvailableHotelById(id, parsedCheckinDate, parsedCheckoutDate);

            long durationDays = ChronoUnit.DAYS.between(parsedCheckinDate, parsedCheckoutDate);

            model.addAttribute("hotel", hotelAvailabilityDTO);
            model.addAttribute("durationDays", durationDays);
            model.addAttribute("checkinDate", checkinDate);
            model.addAttribute("checkoutDate", checkoutDate);
            model.addAttribute("reviewLoadFailed", false);
            loadReviews(id, reviewPage, model);

            return "hotelsearch/hotel-details";


        } catch (DateTimeParseException e) {
            log.error("Invalid date format provided", e);
            redirectAttributes.addFlashAttribute("errorMessage", "Invalid date format. Please use the search form.");
            return "redirect:/search";
        } catch (IllegalArgumentException e) {
            log.error("Invalid arguments provided for URL search", e);
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/search";
        } catch (EntityNotFoundException e) {
            log.error("No hotel found with ID {}", id);
            redirectAttributes.addFlashAttribute("errorMessage", "The selected hotel is no longer available. Please start a new search.");
            return "redirect:/search";
        } catch (Exception e) {
            log.error("An error occurred while searching for hotels", e);
            redirectAttributes.addFlashAttribute("errorMessage", "An unexpected error occurred. Please try again later.");
            return "redirect:/search";
        }
    }

    private void loadReviews(Long hotelId, int page, Model model) {
        try {
            HotelReviewSummaryDTO reviewSummary = reviewService.getHotelReviewSummary(hotelId);
            ReviewPageDTO reviewPage = reviewService.getHotelReviews(hotelId, page);
            model.addAttribute("reviewSummary", reviewSummary);
            model.addAttribute("reviewPage", reviewPage);
        } catch (RuntimeException e) {
            log.error("Could not load reviews for hotel {}; showing hotel details without reviews", hotelId, e);
            model.addAttribute("reviewSummary", new HotelReviewSummaryDTO());
            model.addAttribute("reviewPage", new ReviewPageDTO(List.of(), 1, 0));
            model.addAttribute("reviewLoadFailed", true);
        }
    }

    private void validateCheckinAndCheckoutDates(LocalDate checkinDate, LocalDate checkoutDate) {
        if (checkinDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past");
        }
        if (checkoutDate.isBefore(checkinDate.plusDays(1))) {
            throw new IllegalArgumentException("Check-out date must be after check-in date");
        }
    }

    // The message for the customer, or null if the filters are valid
    private String findCriteriaProblem(HotelSearchCriteria criteria) {
        BigDecimal minPrice = criteria.getMinPrice();
        BigDecimal maxPrice = criteria.getMaxPrice();
        Double minimumRating = criteria.getMinimumRating();
        if (minPrice != null && minPrice.signum() < 0) {
            return "The minimum price cannot be negative.";
        }
        if (maxPrice != null && maxPrice.signum() <= 0) {
            return "The maximum price must be greater than 0.";
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            return "The minimum price cannot be higher than the maximum price.";
        }
        if (minimumRating != null && !(minimumRating >= 1 && minimumRating <= 5)) {
            return "The minimum rating must be between 1 and 5.";
        }
        if (criteria.getSort() != null && !SORT_OPTIONS.contains(criteria.getSort())) {
            return "The selected sort option is invalid.";
        }
        return null;
    }

}
