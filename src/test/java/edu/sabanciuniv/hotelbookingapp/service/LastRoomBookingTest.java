package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Several customers confirm at the same moment, each in a real transaction. This test is not rolled back,
 * so it uses dates that no other test uses and deletes its own bookings.
 */
@SpringBootTest
class LastRoomBookingTest {

    private static final int CUSTOMERS = 8;

    private final LocalDate checkin = LocalDate.now().plusDays(300);
    private final List<Long> bookingIds = new ArrayList<>();

    @Autowired
    private BookingService bookingService;
    @Autowired
    private AvailabilityService availabilityService;
    @Autowired
    private UserService userService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void threeSuitesAreSoldOnlyThreeTimes() throws Exception {
        Long hotelId = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow().getId();
        Long userId = userService.findUserDTOByUsername("customer1@hotel.com").getId();
        assertEquals(3, availabilityService.availableUnits(hotelId, RoomType.SUITE, checkin));

        BookingInitiationDTO oneSuite = BookingInitiationDTO.builder()
                .hotelId(hotelId).checkinDate(checkin).checkoutDate(checkin.plusDays(2))
                .roomSelections(List.of(new RoomSelectionDTO(RoomType.SUITE, 1)))
                .totalPrice(BigDecimal.valueOf(1500)).build();

        ExecutorService executor = Executors.newFixedThreadPool(CUSTOMERS);
        int rejected = 0;
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<BookingDTO>> results = new ArrayList<>();
            for (int i = 0; i < CUSTOMERS; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return bookingService.confirmBooking(oneSuite, userId);
                }));
            }
            start.countDown();

            for (Future<BookingDTO> result : results) {
                try {
                    bookingIds.add(result.get(30, TimeUnit.SECONDS).getId());
                } catch (ExecutionException e) {
                    assertInstanceOf(RoomsUnavailableException.class, e.getCause());
                    rejected++;
                }
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(3, bookingIds.size());
        assertEquals(CUSTOMERS - 3, rejected);
        assertEquals(0, availabilityService.availableUnits(hotelId, RoomType.SUITE, checkin));
    }

    @AfterEach
    void deleteBookings() {
        paymentRepository.deleteAll(paymentRepository.findAll().stream()
                .filter(payment -> bookingIds.contains(payment.getBooking().getId())).toList());
        bookingRepository.deleteAllById(bookingIds);
    }

}
