package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelSearchCriteria;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelSearchDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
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
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Double minimumRating,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            LocalDate parsedCheckinDate = LocalDate.parse(checkinDate);
            LocalDate parsedCheckoutDate = LocalDate.parse(checkoutDate);

            validateCheckinAndCheckoutDates(parsedCheckinDate, parsedCheckoutDate);
            validateSearchCriteria(maxPrice, minimumRating, sort);

            log.info("Searching hotels for city {} between dates {} and {}", city, checkinDate, checkoutDate);
            boolean useRecommendedRanking = "recommended".equalsIgnoreCase(sort);
            HotelSearchCriteria criteria = HotelSearchCriteria.builder()
                    .maxPrice(maxPrice)
                    .minimumRating(minimumRating)
                    .sort(sort)
                    .build();
            List<HotelAvailabilityDTO> hotels = hotelSearchService.findAvailableHotelsByCityAndDate(
                    city, parsedCheckinDate, parsedCheckoutDate, useRecommendedRanking, criteria);

            if (hotels.isEmpty()) {
                model.addAttribute("noHotelsFound", true);
            }

            long durationDays = ChronoUnit.DAYS.between(parsedCheckinDate, parsedCheckoutDate);

            model.addAttribute("hotels", hotels);
            model.addAttribute("city", city);
            model.addAttribute("days", durationDays);
            model.addAttribute("checkinDate", checkinDate);
            model.addAttribute("checkoutDate", checkoutDate);
            model.addAttribute("sort", sort);
            model.addAttribute("maxPrice", maxPrice);
            model.addAttribute("minimumRating", minimumRating);
            model.addAttribute("recommendedUnavailable",
                    useRecommendedRanking && hotels.stream()
                            .anyMatch(hotel -> hotel.getWeightedRecommendedScore() == null));

        } catch (DateTimeParseException e) {
            log.error("Invalid date format provided for URL search", e);
            redirectAttributes.addFlashAttribute("errorMessage", "Invalid date format. Please use the search form.");
            return "redirect:/search";
        } catch (IllegalArgumentException e) {
            log.error("Invalid arguments provided for URL search", e);
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/search";
        } catch (Exception e) {
            log.error("An error occurred while searching for hotels", e);
            redirectAttributes.addFlashAttribute("errorMessage", "An unexpected error occurred. Please try again later.");
            return "redirect:/search";
        }

        return "hotelsearch/search-results";
    }

    @GetMapping("/hotel-details/{id}")
    public String showHotelDetails(@PathVariable Long id, @RequestParam String checkinDate, @RequestParam String checkoutDate, Model model, RedirectAttributes redirectAttributes) {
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
            loadReviews(id, model);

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

    private void loadReviews(Long hotelId, Model model) {
        try {
            HotelReviewSummaryDTO reviewSummary = reviewService.getHotelReviewSummary(hotelId);
            List<ReviewDTO> reviews = reviewService.getHotelReviews(hotelId);
            model.addAttribute("reviewSummary", reviewSummary);
            model.addAttribute("reviews", reviews);
        } catch (RuntimeException e) {
            log.error("Could not load reviews for hotel {}; showing hotel details without reviews", hotelId, e);
            model.addAttribute("reviewSummary", HotelReviewSummaryDTO.builder()
                    .averageRating(0.0)
                    .reviewCount(0)
                    .build());
            model.addAttribute("reviews", List.of());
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

    private void validateSearchCriteria(BigDecimal maxPrice, Double minimumRating, String sort) {
        if (maxPrice != null && maxPrice.signum() <= 0) {
            throw new IllegalArgumentException("Maximum price must be greater than 0.");
        }
        if (minimumRating != null && (minimumRating < 1 || minimumRating > 5)) {
            throw new IllegalArgumentException("Minimum rating must be between 1 and 5.");
        }
        if (sort != null && !List.of(
                "price-low", "price-high", "rating", "recommended").contains(sort.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("The selected sort option is invalid.");
        }
    }

}