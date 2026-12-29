package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.TestPayments;
import edu.sabanciuniv.hotelbookingapp.exception.RoomNeededForBookingsException;
import edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.OutOfOrderBlockRepository;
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
 * Several users want the last rooms at the same moment, each in a real transaction. These tests are not rolled back,
 * so they use dates that no other test uses and delete their own bookings and blocks.
 */
@SpringBootTest
class LastRoomBookingTest {

    private static final int CUSTOMERS = 8;

    private final LocalDate checkin = LocalDate.now().plusDays(300);
    private final List<Long> bookingIds = new ArrayList<>();
    private final List<Long> blockIds = new ArrayList<>();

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
    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private OutOfOrderBlockRepository outOfOrderBlockRepository;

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
                    return bookingService.confirmBooking(oneSuite, userId, 0, TestPayments.card());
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

    @Test
    void suitesAreEitherBookedOrBlocked() throws Exception {
        LocalDate night = checkin.plusDays(10);
        Hotel hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        Long managerId = hotel.getHotelManager().getId();
        Long userId = userService.findUserDTOByUsername("customer1@hotel.com").getId();
        List<Long> suiteIds = roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomType() == RoomType.SUITE).map(RoomUnitDTO::getId).toList();
        BookingInitiationDTO oneSuite = BookingInitiationDTO.builder()
                .hotelId(hotel.getId()).checkinDate(night).checkoutDate(night.plusDays(1))
                .roomSelections(List.of(new RoomSelectionDTO(RoomType.SUITE, 1)))
                .totalPrice(BigDecimal.valueOf(750)).build();

        // Three customers each want a suite while the manager blocks all three
        ExecutorService executor = Executors.newFixedThreadPool(6);
        List<Future<Long>> bookings = new ArrayList<>();
        List<Future<Long>> blocks = new ArrayList<>();
        int rejected = 0;
        try {
            CountDownLatch start = new CountDownLatch(1);
            for (Long suiteId : suiteIds) {
                bookings.add(executor.submit(() -> {
                    start.await();
                    return bookingService.confirmBooking(oneSuite, userId, 0, TestPayments.card()).getId();
                }));
                blocks.add(executor.submit(() -> {
                    start.await();
                    return outOfOrderService.blockRoom(hotel.getId(), managerId, suiteId, night, night.plusDays(1), "Test").getId();
                }));
            }
            start.countDown();
            rejected += collect(bookings, bookingIds, RoomsUnavailableException.class);
            rejected += collect(blocks, blockIds, RoomNeededForBookingsException.class);
        } finally {
            executor.shutdownNow();
        }

        assertEquals(3, bookingIds.size() + blockIds.size());
        assertEquals(3, rejected);
        assertEquals(0, availabilityService.availableUnits(hotel.getId(), RoomType.SUITE, night));
    }

    // Adds the IDs that were saved and returns how many were rejected
    private int collect(List<Future<Long>> results, List<Long> savedIds, Class<? extends Exception> expectedRejection) throws Exception {
        int rejected = 0;
        for (Future<Long> result : results) {
            try {
                savedIds.add(result.get(30, TimeUnit.SECONDS));
            } catch (ExecutionException e) {
                assertInstanceOf(expectedRejection, e.getCause());
                rejected++;
            }
        }
        return rejected;
    }

    @AfterEach
    void deleteBookingsAndBlocks() {
        outOfOrderBlockRepository.deleteAllById(blockIds);
        paymentRepository.deleteAll(paymentRepository.findAll().stream()
                .filter(payment -> bookingIds.contains(payment.getBooking().getId())).toList());
        bookingRepository.deleteAllById(bookingIds);
    }

}
