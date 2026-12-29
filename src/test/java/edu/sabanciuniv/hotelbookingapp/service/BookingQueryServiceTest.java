package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.TestPayments;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.RoomUnit;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Uses a seed hotel that has no bookings. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class BookingQueryServiceTest {

    // A range of three nights
    private final LocalDate from = LocalDate.now().plusDays(30);
    private final LocalDate to = from.plusDays(3);

    @Autowired
    private BookingQueryService bookingQueryService;
    @Autowired
    private BookingService bookingService;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private RoomAssignmentRepository roomAssignmentRepository;

    private Hotel hotel;
    private Customer customer;

    @BeforeEach
    void findSeedData() {
        hotel = hotelRepository.findByName("InterContinental Berlin").orElseThrow();
        customer = customerRepository.findAll().get(0);
    }

    @Test
    void checkoutNightIsNotCounted() {
        save(hotel, from, from.plusDays(1), BookingStatus.CONFIRMED, RoomType.DELUXE, 2);

        assertEquals(List.of(2, 0, 0), bookedDeluxe());
    }

    @Test
    void onlyStatusesThatHoldRoomsAreCounted() {
        int rooms = 1;
        for (BookingStatus status : BookingStatus.values()) {
            save(hotel, from, to, status, RoomType.DELUXE, rooms);
            rooms *= 10;
        }

        // CONFIRMED 1 + CHECKED_IN 10 + CHECKED_OUT 100, without CANCELLED 1000 and NO_SHOW 10000
        assertEquals(List.of(111, 111, 111), bookedDeluxe());
    }

    @Test
    void partlyOverlappingBookingCountsOnlyOnTheSharedNights() {
        save(hotel, from.minusDays(2), from.plusDays(1), BookingStatus.CONFIRMED, RoomType.DELUXE, 1);
        save(hotel, to.minusDays(1), to.plusDays(4), BookingStatus.CONFIRMED, RoomType.DELUXE, 3);

        assertEquals(List.of(1, 0, 3), bookedDeluxe());
    }

    @Test
    void bookingsThatOnlyTouchTheRangeAreNotListed() {
        save(hotel, from.minusDays(2), from, BookingStatus.CONFIRMED, RoomType.DELUXE, 1);
        save(hotel, to, to.plusDays(2), BookingStatus.CONFIRMED, RoomType.DELUXE, 1);

        assertEquals(List.of(), bookingQueryService.bookingsHoldingRooms(hotel.getId(), RoomType.DELUXE, from, to));
    }

    @Test
    void otherRoomTypesAndHotelsAreIgnored() {
        Hotel otherHotel = hotelRepository.findByName("The Ritz-Carlton Berlin").orElseThrow();
        save(hotel, from, to, BookingStatus.CONFIRMED, RoomType.SINGLE, 5);
        save(otherHotel, from, to, BookingStatus.CONFIRMED, RoomType.DELUXE, 5);

        assertEquals(List.of(0, 0, 0), bookedDeluxe());
    }

    @Test
    void bookingsAreListedWithTheirDetailsEarliestFirst() {
        Booking later = save(hotel, from.plusDays(1), to, BookingStatus.CONFIRMED, RoomType.DELUXE, 2);
        Booking earlier = save(hotel, from, to, BookingStatus.CHECKED_IN, RoomType.DELUXE, 1);

        List<BookingSummaryDTO> bookings =
                bookingQueryService.bookingsHoldingRooms(hotel.getId(), RoomType.DELUXE, from, to);

        assertEquals(List.of(earlier.getId(), later.getId()),
                bookings.stream().map(BookingSummaryDTO::getBookingId).toList());
        assertEquals(new BookingSummaryDTO(later.getId(), later.getConfirmationNumber(), "Kaya Alp Koker",
                from.plusDays(1), to, BookingStatus.CONFIRMED, 2), bookings.get(1));
    }

    @Test
    void bookingMadeByACustomerIsConfirmedAndCounted() {
        bookingService.confirmBooking(BookingInitiationDTO.builder()
                .hotelId(hotel.getId()).checkinDate(from).checkoutDate(to)
                .roomSelections(List.of(new RoomSelectionDTO(RoomType.DELUXE, 2)))
                .totalPrice(BigDecimal.valueOf(2040)).build(), customer.getUser().getId(), 0, TestPayments.card());

        assertEquals(List.of(2, 2, 2), bookedDeluxe());
        assertEquals(BookingStatus.CONFIRMED, bookingQueryService
                .bookingsHoldingRooms(hotel.getId(), RoomType.DELUXE, from, to).get(0).getStatus());
    }

    @Test
    void roomIsOccupiedOnlyWhileItsBookingIsCheckedIn() {
        RoomUnit room = saveRoom("901");
        RoomUnit otherRoom = saveRoom("902");
        Booking booking = save(hotel, from, to, BookingStatus.CONFIRMED, RoomType.DELUXE, 1);
        roomAssignmentRepository.save(RoomAssignment.builder().booking(booking).roomUnit(room).build());

        for (BookingStatus status : BookingStatus.values()) {
            booking.setStatus(status);
            bookingRepository.flush();
            assertEquals(status == BookingStatus.CHECKED_IN, bookingQueryService.isRoomOccupied(room.getId()), status.name());
            assertFalse(bookingQueryService.isRoomOccupied(otherRoom.getId()));
        }
    }

    private RoomUnit saveRoom(String roomNumber) {
        return roomUnitRepository.save(RoomUnit.builder().hotel(hotel).roomType(RoomType.DELUXE).roomNumber(roomNumber).build());
    }

    // Booked deluxe rooms on each night of the range
    private List<Integer> bookedDeluxe() {
        Map<LocalDate, Integer> booked =
                bookingQueryService.bookedRoomsPerNight(hotel.getId(), RoomType.DELUXE, from, to);
        assertEquals(from.datesUntil(to).toList(), List.copyOf(booked.keySet()));
        return List.copyOf(booked.values());
    }

    private Booking save(Hotel hotel, LocalDate checkin, LocalDate checkout, BookingStatus status, RoomType roomType, int rooms) {
        Booking booking = Booking.builder().hotel(hotel).customer(customer)
                .checkinDate(checkin).checkoutDate(checkout).status(status).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType).count(rooms).build());
        return bookingRepository.save(booking);
    }

}
