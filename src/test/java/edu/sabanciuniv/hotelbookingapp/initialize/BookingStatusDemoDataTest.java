package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.HousekeepingService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Creates the demo bookings again at a hotel without bookings, because other tests may change the ones made at the
 * start. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class BookingStatusDemoDataTest {

    @Autowired
    private BookingStatusDemoData demoData;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PricingService pricingService;
    @Autowired
    private HousekeepingService housekeepingService;

    private Hotel hotel;
    private List<Booking> bookings;

    @BeforeEach
    void createDemoData() {
        hotel = hotelRepository.findByName("The Ritz-Carlton Berlin").orElseThrow();
        assertEquals(List.of(), bookingRepository.findBookingsByHotelId(hotel.getId()));
        demoData.create(userRepository.findByUsername("customer1@hotel.com").getCustomer(), hotel);
        bookingRepository.flush();
        bookings = bookingRepository.findBookingsByHotelId(hotel.getId());
    }

    @Test
    void everyStatusHasABooking() {
        assertEquals(EnumSet.allOf(BookingStatus.class), bookings.stream().map(Booking::getStatus).collect(Collectors.toSet()));
    }

    @Test
    void everyBookingHasNightPricesThatMatchThePayment() {
        for (Booking booking : bookings) {
            List<NightPriceDTO> nights = pricingService.findNightPrices(booking.getId());

            assertEquals(ChronoUnit.DAYS.between(booking.getCheckinDate(), booking.getCheckoutDate()), nights.size());
            BigDecimal total = nights.stream().map(NightPriceDTO::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, booking.getPayment().getTotalPrice().compareTo(total));
        }
    }

    @Test
    void roomBoardShowsTheCheckedInGuest() {
        assertEquals(1, housekeepingService.board(hotel.getId(), null, null).getRoomsPerStatus().get(RoomStatus.OCCUPIED));
    }

    @Test
    void oneBookingIsReadyForTheNoShowJob() {
        assertEquals(1, bookings.stream().filter(booking -> booking.getStatus() == BookingStatus.CONFIRMED
                && booking.getCheckinDate().isBefore(LocalDate.now())).count());
    }

}
