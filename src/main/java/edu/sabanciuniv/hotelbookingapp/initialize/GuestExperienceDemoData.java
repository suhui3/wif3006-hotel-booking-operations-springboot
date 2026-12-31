package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.ServiceRequest;
import edu.sabanciuniv.hotelbookingapp.model.Staff;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ServiceRequestRepository;
import edu.sabanciuniv.hotelbookingapp.repository.StaffRepository;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Demo data for Module 5: finished stays with reviews at the three Istanbul hotels (UC-21, UC-22 and UC-25), a stay
 * that is too old to review (UC-23), and service requests (UC-24). TestDataInitializer calls it once, in its
 * transaction, after the demo data of Modules 3 and 4. The checked-out booking of customer1 from Module 3 has no
 * review, so that one can be written. All dates are counted from the day the database was created.
 */
@Component
@RequiredArgsConstructor
public class GuestExperienceDemoData {

    // One 5-star review: the highest average, but not the highest weighted score
    public static final String FEW_REVIEWS_HOTEL_NAME = "Four Seasons Hotel Istanbul";
    // Six reviews averaging 4.7: first in the Recommended sort, and two pages of reviews
    public static final String MANY_REVIEWS_HOTEL_NAME = "Swissotel The Bosphorus Istanbul";

    private static final RoomType ROOM_TYPE = RoomType.DOUBLE;

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final HotelRepository hotelRepository;
    private final StaffRepository staffRepository;
    private final ReviewRepository reviewRepository;
    private final ServiceRequestRepository serviceRequestRepository;
    private final PaymentService paymentService;
    private final PricingService pricingService;

    void create() {
        Customer guest1 = findCustomer("guest1@hotel.com");
        Customer guest2 = findCustomer("guest2@hotel.com");
        Customer guest3 = findCustomer("guest3@hotel.com");
        Customer guest4 = findCustomer("guest4@hotel.com");
        Hotel manyReviews = findHotel(MANY_REVIEWS_HOTEL_NAME);
        Hotel fewReviews = findHotel(FEW_REVIEWS_HOTEL_NAME);
        Hotel lowRating = findHotel(FrontDeskDemoData.HOTEL_NAME);

        review(finishedStay(guest1, manyReviews, 26), 5, "Wonderful view of the Bosphorus and very friendly staff.");
        review(finishedStay(guest2, manyReviews, 23), 4, "Comfortable room. Breakfast was busy at the weekend.");
        review(finishedStay(guest3, manyReviews, 20), 5, "Everything was spotless, and check-in took two minutes.");
        review(finishedStay(guest4, manyReviews, 17), 5, "The pool alone is worth the trip.");
        review(finishedStay(guest1, manyReviews, 14), 4, "Just as good the second time, although the lift was slow.");
        review(finishedStay(guest2, manyReviews, 11), 5, "Quiet room and an excellent dinner.");

        review(finishedStay(guest3, fewReviews, 12), 5, "A perfect stay from start to finish.");

        review(finishedStay(guest4, lowRating, 25), 3, "Beautiful building, but the room was smaller than expected.");
        review(finishedStay(guest1, lowRating, 21), 3, "Good location. The air conditioning was noisy.");

        // The 30-day review period has ended
        finishedStay(guest2, fewReviews, 40);

        findCheckedInBooking("customer1@hotel.com").ifPresent(booking -> {
            request(booking, ServiceRequestType.TOWELS, "Two extra bath towels, please.", ServiceRequestStatus.PENDING, null);
            request(booking, ServiceRequestType.REPAIR, "The bedside lamp does not work.", ServiceRequestStatus.IN_PROGRESS, "staff6@hotel.com");
        });
        findCheckedInBooking("guest3@hotel.com").ifPresent(booking ->
                request(booking, ServiceRequestType.OTHER, "Could we have a late breakfast?", ServiceRequestStatus.RESOLVED, "staff8@hotel.com"));
    }

    private Customer findCustomer(String username) {
        return customerRepository.findByUsername(username).orElseThrow();
    }

    private Hotel findHotel(String name) {
        return hotelRepository.findByName(name).orElseThrow();
    }

    private Optional<Booking> findCheckedInBooking(String username) {
        return bookingRepository.findBookingsByCustomerId(findCustomer(username).getId()).stream()
                .filter(booking -> booking.getStatus() == BookingStatus.CHECKED_IN)
                .findFirst();
    }

    // Two nights. Not BookingService, because it rejects check-in dates in the past and saves the current time.
    private Booking finishedStay(Customer customer, Hotel hotel, int daysSinceCheckout) {
        LocalDate checkoutDate = LocalDate.now().minusDays(daysSinceCheckout);
        LocalDate checkinDate = checkoutDate.minusDays(2);
        StayQuoteDTO quote = pricingService.quote(hotel.getId(), checkinDate, checkoutDate,
                List.of(new RoomSelectionDTO(ROOM_TYPE, 1)));

        Booking booking = Booking.builder().customer(customer).hotel(hotel)
                .checkinDate(checkinDate).checkoutDate(checkoutDate)
                .status(BookingStatus.CHECKED_OUT).lastStatusTrigger(BookingStatusTrigger.STAFF)
                .checkedInAt(checkinDate.atTime(15, 0)).checkedOutAt(checkoutDate.atTime(11, 0))
                .statusChangedAt(checkoutDate.atTime(11, 0)).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(ROOM_TYPE).count(1).build());
        bookingRepository.save(booking);
        booking.setPayment(paymentService.savePayment(
                BookingInitiationDTO.builder().totalPrice(quote.getTotal()).build(), booking));
        pricingService.saveNightPrices(booking.getId(), quote);
        return booking;
    }

    private void review(Booking booking, int rating, String comment) {
        reviewRepository.save(Review.builder().booking(booking).customer(booking.getCustomer()).hotel(booking.getHotel())
                .rating(rating).comment(comment).build());
    }

    private void request(Booking booking, ServiceRequestType type, String description, ServiceRequestStatus status, String handledBy) {
        Staff staff = handledBy == null ? null : staffRepository.findAll().stream()
                .filter(found -> found.getUser().getUsername().equals(handledBy))
                .findFirst().orElseThrow();
        serviceRequestRepository.save(ServiceRequest.builder().booking(booking).hotel(booking.getHotel())
                .type(type).description(description).status(status).handledBy(staff).build());
    }

}
