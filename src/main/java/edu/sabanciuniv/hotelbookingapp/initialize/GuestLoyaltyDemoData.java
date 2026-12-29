package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Role;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
class GuestLoyaltyDemoData {
    private final CustomerRepository customers;
    private final BookingRepository bookings;
    private final PasswordEncoder encoder;
    private final PricingService pricing;
    private final PaymentService payments;
    private final LoyaltyService loyalty;

    void create(Role customerRole, Hotel hotel) {
        User user = User.builder().username("loyalty@hotel.com").name("Loyalty").lastName("Guest")
                .password(encoder.encode("demo123")).role(customerRole).build();
        Customer customer = customers.save(Customer.builder().user(user).build());
        LocalDate checkout = LocalDate.now().minusMonths(2);
        LocalDate checkin = checkout.minusDays(5);
        var quote = pricing.quote(hotel.getId(), checkin, checkout, List.of(new RoomSelectionDTO(RoomType.SINGLE, 1)));
        Booking booking = Booking.builder().customer(customer).hotel(hotel)
                .checkinDate(checkin).checkoutDate(checkout).status(BookingStatus.CHECKED_OUT)
                .checkedInAt(checkin.atTime(15, 0)).checkedOutAt(checkout.atTime(11, 0))
                .statusChangedAt(checkout.atTime(11, 0)).lastStatusTrigger(BookingStatusTrigger.STAFF)
                .build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SINGLE).count(1).build());
        bookings.save(booking);
        booking.setPayment(payments.savePayment(BookingInitiationDTO.builder().totalPrice(quote.getTotal()).build(), booking));
        pricing.saveNightPrices(booking.getId(), quote);
        loyalty.awardForStay(customer.getId(), booking.getId(), 5);
    }
}
