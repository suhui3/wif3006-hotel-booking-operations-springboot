package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.TestPayments;
import edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.MonthlyAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Uses the seed hotel with 10 deluxe and 0 suite rooms. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class AvailabilityServiceTest {

    private final LocalDate checkin = LocalDate.now().plusDays(30);

    @Autowired
    private AvailabilityService availabilityService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private BookingService bookingService;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private CustomerRepository customerRepository;

    private Hotel hotel;
    private Customer customer;

    @BeforeEach
    void findSeedData() {
        hotel = hotelRepository.findByName("InterContinental Berlin").orElseThrow();
        customer = customerRepository.findAll().get(0);
    }

    @Test
    void stayUsesTheNightWithTheFewestFreeRooms() {
        book(checkin, checkin.plusDays(3), 2);
        book(checkin.plusDays(1), checkin.plusDays(2), 8);

        assertEquals(8, availabilityService.availableUnits(hotel.getId(), RoomType.DELUXE, checkin));
        assertEquals(0, availabilityService.availableUnits(hotel.getId(), RoomType.DELUXE, checkin.plusDays(1)));
        assertEquals(0, freeDeluxe(checkin, checkin.plusDays(3)));
    }

    @Test
    void roomIsFreeAgainOnTheCheckoutDate() {
        book(checkin, checkin.plusDays(2), 10);

        assertEquals(10, freeDeluxe(checkin.plusDays(2), checkin.plusDays(4)));
        assertEquals(10, freeDeluxe(checkin.minusDays(2), checkin));
    }

    @Test
    void cancelledBookingReleasesItsRooms() {
        Booking booking = book(checkin, checkin.plusDays(2), 10);
        assertEquals(0, freeDeluxe(checkin, checkin.plusDays(2)));

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.saveAndFlush(booking);

        assertEquals(10, freeDeluxe(checkin, checkin.plusDays(2)));
    }

    @Test
    void addedRoomsAreAvailableImmediately() {
        roomUnitService.addUnits(hotel.getId(), hotel.getHotelManager().getId(), RoomType.DELUXE, List.of("311"));

        assertEquals(11, freeDeluxe(checkin, checkin.plusDays(1)));
    }

    @Test
    void checkoutMustBeAfterCheckin() {
        assertThrows(IllegalArgumentException.class, () -> freeDeluxe(checkin, checkin));
        assertThrows(IllegalArgumentException.class, () -> freeDeluxe(checkin, checkin.minusDays(1)));
    }

    @Test
    void monthlyAvailabilityHasOneValuePerNightForEachOfferedType() {
        YearMonth february = YearMonth.of(2028, 2);  // 29 nights
        book(LocalDate.of(2028, 1, 30), LocalDate.of(2028, 2, 2), 4);
        book(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 3), 10);

        MonthlyAvailabilityDTO month =
                availabilityService.monthlyAvailability(hotel.getId(), hotel.getHotelManager().getId(), february);

        assertEquals(29, month.getNights().size());
        assertEquals(List.of(RoomType.SINGLE, RoomType.DOUBLE, RoomType.DELUXE),
                month.getRows().stream().map(MonthlyAvailabilityDTO.Row::getRoomType).toList());
        List<Integer> deluxe = month.getRows().get(2).getFreeRooms();
        assertEquals(29, deluxe.size());
        assertEquals(List.of(6, 10), deluxe.subList(0, 2));
        assertEquals(List.of(10, 0), deluxe.subList(27, 29));
    }

    @Test
    void anotherManagersHotelIsRejected() {
        assertThrows(EntityNotFoundException.class,
                () -> availabilityService.monthlyAvailability(hotel.getId(), -1L, YearMonth.now()));
    }

    @Test
    void lastRoomsCanBeBookedButNotOneMore() {
        confirm(new RoomSelectionDTO(RoomType.DELUXE, 10));
        long bookings = bookingRepository.count();

        RoomsUnavailableException e = assertThrows(RoomsUnavailableException.class,
                () -> confirm(new RoomSelectionDTO(RoomType.SINGLE, 1), new RoomSelectionDTO(RoomType.DELUXE, 1)));

        assertEquals("Deluxe rooms are sold out for these dates. Please choose another room type or other dates.", e.getMessage());
        assertEquals(bookings, bookingRepository.count());
    }

    @Test
    void sameTypeSentTwiceIsAddedUp() {
        RoomsUnavailableException e = assertThrows(RoomsUnavailableException.class,
                () -> confirm(new RoomSelectionDTO(RoomType.DELUXE, 6), new RoomSelectionDTO(RoomType.DELUXE, 6)));
        assertEquals("Only 10 Deluxe room(s) left for these dates. Please choose again.", e.getMessage());

        // The sum must not overflow into a negative number
        assertThrows(RoomsUnavailableException.class, () -> confirm(
                new RoomSelectionDTO(RoomType.DELUXE, Integer.MAX_VALUE), new RoomSelectionDTO(RoomType.DELUXE, Integer.MAX_VALUE)));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void finalCheckNeedsATransactionToHoldItsLock() {
        assertThrows(IllegalTransactionStateException.class, () -> availabilityService.requireAvailable(
                hotel.getId(), checkin, checkin.plusDays(1), List.of(new RoomSelectionDTO(RoomType.DELUXE, 1))));
    }

    private int freeDeluxe(LocalDate from, LocalDate to) {
        return availabilityService.availableForStay(hotel.getId(), RoomType.DELUXE, from, to);
    }

    // The total is the price of 10 deluxe rooms for 2 nights. The rooms are checked before the price.
    private void confirm(RoomSelectionDTO... selections) {
        bookingService.confirmBooking(BookingInitiationDTO.builder()
                .hotelId(hotel.getId()).checkinDate(checkin).checkoutDate(checkin.plusDays(2))
                .roomSelections(List.of(selections)).totalPrice(BigDecimal.valueOf(6800)).build(), customer.getUser().getId(), 0, TestPayments.card());
    }

    private Booking book(LocalDate from, LocalDate to, int deluxeRooms) {
        Booking booking = Booking.builder().hotel(hotel).customer(customer).checkinDate(from).checkoutDate(to).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.DELUXE).count(deluxeRooms).build());
        return bookingRepository.save(booking);
    }

}
