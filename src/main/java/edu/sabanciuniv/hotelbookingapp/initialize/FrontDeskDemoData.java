package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Role;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Demo data for Module 4: arrivals and departures (UC-16 to UC-18) at the hotel of staff8. TestDataInitializer
 * calls it once, in its transaction. All dates are counted from the day the database was created.
 */
@Component
@RequiredArgsConstructor
public class FrontDeskDemoData {

    public static final String HOTEL_NAME = "Ciragan Palace Kempinski Istanbul";

    private final HotelRepository hotelRepository;
    private final CustomerRepository customerRepository;
    private final BookingRepository bookingRepository;
    private final RoomUnitRepository roomUnitRepository;
    private final RoomAssignmentRepository roomAssignmentRepository;
    private final PaymentService paymentService;
    private final PricingService pricingService;
    private final PasswordEncoder passwordEncoder;

    void create(Role customerRole) {
        LocalDate today = LocalDate.now();
        Hotel hotel = hotelRepository.findByName(HOTEL_NAME).orElseThrow();
        Customer guest1 = addGuest("guest1@hotel.com", "Aisha", "Rahman", customerRole);
        Customer guest2 = addGuest("guest2@hotel.com", "Daniel", "Lee", customerRole);
        Customer guest3 = addGuest("guest3@hotel.com", "Priya", "Nair", customerRole);
        Customer guest4 = addGuest("guest4@hotel.com", "Marco", "Rossi", customerRole);

        // Arrivals: one room, two rooms of different types, and one for tomorrow
        book(guest1, hotel, today, today.plusDays(2), new RoomSelectionDTO(RoomType.SINGLE, 1));
        book(guest2, hotel, today, today.plusDays(3), new RoomSelectionDTO(RoomType.SINGLE, 1),
                new RoomSelectionDTO(RoomType.DOUBLE, 1));
        book(guest1, hotel, today.plusDays(1), today.plusDays(4), new RoomSelectionDTO(RoomType.SUITE, 1));

        // Departures: one due today and one that is overdue
        checkIn(book(guest3, hotel, today.minusDays(2), today, new RoomSelectionDTO(RoomType.DOUBLE, 1)), "205");
        checkIn(book(guest4, hotel, today.minusDays(3), today.minusDays(1), new RoomSelectionDTO(RoomType.DELUXE, 1)), "301");
    }

    private Customer addGuest(String username, String name, String lastName, Role customerRole) {
        User user = User.builder().username(username).password(passwordEncoder.encode("1"))
                .name(name).lastName(lastName).role(customerRole).build();
        return customerRepository.save(Customer.builder().user(user).build());
    }

    // Not BookingService.confirmBooking, because it rejects check-in dates in the past
    private Booking book(Customer customer, Hotel hotel, LocalDate checkinDate, LocalDate checkoutDate, RoomSelectionDTO... rooms) {
        StayQuoteDTO quote = pricingService.quote(hotel.getId(), checkinDate, checkoutDate, List.of(rooms));

        Booking booking = Booking.builder().customer(customer).hotel(hotel)
                .checkinDate(checkinDate).checkoutDate(checkoutDate).build();
        for (RoomSelectionDTO room : rooms) {
            booking.getBookedRooms().add(BookedRoom.builder().booking(booking)
                    .roomType(room.getRoomType()).count(room.getCount()).build());
        }
        bookingRepository.save(booking);
        booking.setPayment(paymentService.savePayment(
                BookingInitiationDTO.builder().totalPrice(quote.getTotal()).build(), booking));
        pricingService.saveNightPrices(booking.getId(), quote);
        return booking;
    }

    // Not FrontDeskService.checkIn, because it allows check-in only during the stay and saves the current time
    private void checkIn(Booking booking, String roomNumber) {
        booking.setStatus(BookingStatus.CHECKED_IN);
        booking.setLastStatusTrigger(BookingStatusTrigger.STAFF);
        booking.setCheckedInAt(booking.getCheckinDate().atTime(15, 0));
        booking.setStatusChangedAt(booking.getCheckedInAt());
        roomAssignmentRepository.save(RoomAssignment.builder().booking(booking)
                .roomUnit(roomUnitRepository.findByHotel_Id(booking.getHotel().getId()).stream()
                        .filter(unit -> unit.getRoomNumber().equals(roomNumber)).findFirst().orElseThrow())
                .build());
    }

}
