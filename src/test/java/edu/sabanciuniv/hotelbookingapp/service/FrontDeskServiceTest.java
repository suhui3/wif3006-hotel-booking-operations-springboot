package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.exception.BillGenerationException;
import edu.sabanciuniv.hotelbookingapp.initialize.FrontDeskDemoData;
import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.CheckOutResultDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.FrontDeskDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.FrontDeskRowDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomBoardRowDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StaffBookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.FrontDeskServiceImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

/**
 * Uses the small demo hotel of staff1, where rooms 102, 203 and 301 are dirty. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class FrontDeskServiceTest {

    private final LocalDate today = LocalDate.now();

    @Autowired
    private FrontDeskService frontDeskService;
    @Autowired
    private HousekeepingService housekeepingService;
    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private BookingService bookingService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private LoyaltyService loyaltyService;
    @Autowired
    private BillService billService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private RoomAssignmentRepository roomAssignmentRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private TransactionTemplate transactionTemplate;

    private Hotel hotel;
    private Customer customer;
    private Long staffUserId;

    @BeforeEach
    void findDemoHotel() {
        hotel = hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow();
        customer = userRepository.findByUsername("customer1@hotel.com").getCustomer();
        staffUserId = userRepository.findByUsername("staff1@hotel.com").getId();
    }

    @Test
    void listsHaveTheBookingsOfTheSelectedDate() {
        Booking arrival = book(today, today.plusDays(2), RoomType.SINGLE, 1);
        Booking tomorrowsArrival = book(today.plusDays(1), today.plusDays(2), RoomType.SINGLE, 1);
        Booking departure = stay(today.minusDays(2), today, "103");
        Booking overdue = stay(today.minusDays(3), today.minusDays(1), "104");
        Booking tomorrowsDeparture = stay(today.minusDays(1), today.plusDays(1), "201");

        FrontDeskDTO lists = frontDeskService.arrivalsAndDepartures(hotel.getId(), today);
        assertEquals(List.of(arrival.getId()), ids(lists.getArrivals()));
        assertEquals(List.of(overdue.getId(), departure.getId()), ids(lists.getDepartures()));
        assertTrue(lists.getDepartures().get(0).isOverdue());
        assertFalse(lists.getDepartures().get(1).isOverdue());
        assertEquals(List.of("103"), lists.getDepartures().get(1).getRoomNumbers());

        FrontDeskDTO tomorrow = frontDeskService.arrivalsAndDepartures(hotel.getId(), today.plusDays(1));
        assertEquals(List.of(tomorrowsArrival.getId()), ids(tomorrow.getArrivals()));
        assertEquals(List.of(tomorrowsDeparture.getId()), ids(tomorrow.getDepartures()));
    }

    @Test
    void demoDataHasArrivalsAndDepartures() {
        Long demoHotelId = hotelRepository.findByName(FrontDeskDemoData.HOTEL_NAME).orElseThrow().getId();

        FrontDeskDTO lists = frontDeskService.arrivalsAndDepartures(demoHotelId, today);

        assertEquals(2, lists.getArrivals().size());
        assertEquals(List.of(true, false), lists.getDepartures().stream().map(FrontDeskRowDTO::isOverdue).toList());
    }

    @Test
    void checkInAssignsTheRoomsAndMakesThemOccupied() {
        Booking booking = book(today, today.plusDays(2), RoomType.SINGLE, 2);

        assertEquals(List.of("101", "103"), checkIn(booking, "103", "101"));

        assertEquals(BookingStatus.CHECKED_IN, booking.getStatus());
        assertEquals(RoomStatus.OCCUPIED, statusOf("101"));
        assertEquals(RoomStatus.OCCUPIED, statusOf("103"));
        assertEquals(List.of("101", "103"), details(booking).getRoomNumbers());
        assertTrue(details(booking).isCheckOutAllowed());
        assertThrows(IllegalStateException.class, () -> checkIn(booking, "101", "103"));
    }

    @Test
    void onlyReadyRoomsAreOffered() {
        stay(today.minusDays(1), today.plusDays(1), "104");
        outOfOrderService.blockRoom(hotel.getId(), hotel.getHotelManager().getId(), unitId("101"),
                today.plusDays(1), today.plusDays(2), "Water leak");
        Booking booking = book(today, today.plusDays(2), RoomType.SINGLE, 1);

        // 101 is blocked tomorrow, 102 is dirty and 104 is occupied
        assertEquals(List.of("103"), details(booking).getRoomSlots().get(0).getReadyRooms().stream()
                .map(RoomUnitDTO::getRoomNumber).toList());
        for (String roomNumber : List.of("101", "102", "104", "202")) {
            assertThrows(IllegalArgumentException.class, () -> checkIn(booking, roomNumber), roomNumber);
        }
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(List.of(), details(booking).getRoomNumbers());
    }

    @Test
    void twoRoomsBookedButOnlyOneIsClean() {
        Booking booking = book(today, today.plusDays(1), RoomType.DELUXE, 2);

        assertEquals("Not enough Deluxe rooms are ready: 2 needed, 1 ready", details(booking).getRoomShortage());
        assertThrows(IllegalArgumentException.class, () -> checkIn(booking, "301", "302"));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());

        housekeepingService.markClean(hotel.getId(), unitId("301"));
        assertNull(details(booking).getRoomShortage());
        assertEquals(List.of("301", "302"), checkIn(booking, "301", "302"));
    }

    @Test
    void bookingForTomorrowCannotBeCheckedInToday() {
        Booking booking = book(today.plusDays(1), today.plusDays(2), RoomType.SINGLE, 1);

        assertFalse(details(booking).isCheckInAllowed());
        assertEquals(details(booking).getCheckInProblem(),
                assertThrows(IllegalStateException.class, () -> checkIn(booking, "101")).getMessage());
    }

    @Test
    void lateArrivalCanStillCheckIn() {
        Booking booking = book(today.minusDays(1), today.plusDays(1), RoomType.SINGLE, 1);
        book(today.minusDays(2), today, RoomType.SINGLE, 1); // the stay has ended, so it is not listed
        assertEquals(List.of(booking.getId()), ids(frontDeskService.arrivalsAndDepartures(hotel.getId(), today).getArrivals()));

        assertEquals(List.of("101"), checkIn(booking, "101"));
    }

    @Test
    void bookingOfAnotherHotelIsNotFound() {
        Long otherHotelId = hotelRepository.findByName(FrontDeskDemoData.HOTEL_NAME).orElseThrow().getId();
        Booking arrival = book(today, today.plusDays(1), RoomType.SINGLE, 1);
        Booking stay = stay(today.minusDays(1), today, "103");

        assertThrows(EntityNotFoundException.class, () -> frontDeskService.findBooking(otherHotelId, arrival.getId()));
        assertThrows(EntityNotFoundException.class,
                () -> frontDeskService.checkIn(otherHotelId, arrival.getId(), staffUserId, List.of(unitId("101"))));
        assertThrows(EntityNotFoundException.class, () -> frontDeskService.checkOut(otherHotelId, stay.getId(), staffUserId));
        assertEquals(BookingStatus.CONFIRMED, arrival.getStatus());
        assertEquals(BookingStatus.CHECKED_IN, stay.getStatus());
    }

    @Test
    void earlyCheckOutMakesTheRoomDirtyAndAwardsOnlyTheNightsStayed() {
        long pointsBefore = loyaltyService.getSummary(customer.getId()).balance();
        Booking booking = stay(today.minusDays(2), today.plusDays(3), "103");
        assertTrue(details(booking).isEarlyCheckOut());

        CheckOutResultDTO result = frontDeskService.checkOut(hotel.getId(), booking.getId(), staffUserId);

        assertEquals(new CheckOutResultDTO(List.of("103"), 2L, 200L), result);
        assertEquals(BookingStatus.CHECKED_OUT, booking.getStatus());
        assertEquals(RoomStatus.DIRTY, statusOf("103"));
        assertEquals(pointsBefore + 200, loyaltyService.getSummary(customer.getId()).balance());
        assertThrows(IllegalStateException.class,
                () -> frontDeskService.checkOut(hotel.getId(), booking.getId(), staffUserId));
    }

    @Test
    void checkOutIsCompleteEvenIfThePointsFail() {
        LoyaltyService brokenLoyaltyService = mock(LoyaltyService.class);
        doThrow(new RuntimeException("Database error")).when(brokenLoyaltyService).awardForStay(anyLong(), anyLong(), anyLong());
        FrontDeskService service = new FrontDeskServiceImpl(bookingService, roomUnitService, outOfOrderService,
                brokenLoyaltyService, billService, roomAssignmentRepository, entityManager, transactionTemplate);
        Booking booking = stay(today.minusDays(1), today, "103");

        CheckOutResultDTO result = service.checkOut(hotel.getId(), booking.getId(), staffUserId);

        assertNull(result.getPointsEarned());
        assertEquals(BookingStatus.CHECKED_OUT, booking.getStatus());
        assertEquals(RoomStatus.DIRTY, statusOf("103"));
    }

    @Test
    void guestStaysCheckedInIfTheBillCannotBeGenerated() {
        Booking booking = stay(today.minusDays(1), today, "103");
        var payment = booking.getPayment();
        booking.setPayment(null);
        paymentRepository.delete(payment);
        paymentRepository.flush();

        // The front desk still opens
        assertEquals(List.of(booking.getId()),
                ids(frontDeskService.arrivalsAndDepartures(hotel.getId(), today).getDepartures()));
        assertNull(details(booking).getBill());
        assertFalse(details(booking).isCheckOutAllowed());
        assertEquals(details(booking).getBillProblem(), assertThrows(BillGenerationException.class,
                () -> frontDeskService.checkOut(hotel.getId(), booking.getId(), staffUserId)).getMessage());
        assertEquals(BookingStatus.CHECKED_IN, booking.getStatus());
        assertEquals(RoomStatus.OCCUPIED, statusOf("103"));
    }

    @Test
    void guestWhoIsNotCheckedInCannotCheckOut() {
        Booking booking = book(today, today.plusDays(1), RoomType.SINGLE, 1);

        assertThrows(IllegalStateException.class, () -> frontDeskService.checkOut(hotel.getId(), booking.getId(), staffUserId));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
    }

    private StaffBookingDTO details(Booking booking) {
        return frontDeskService.findBooking(hotel.getId(), booking.getId());
    }

    private List<String> checkIn(Booking booking, String... roomNumbers) {
        return frontDeskService.checkIn(hotel.getId(), booking.getId(), staffUserId,
                Arrays.stream(roomNumbers).map(this::unitId).toList());
    }

    private Booking book(LocalDate checkinDate, LocalDate checkoutDate, RoomType roomType, int count) {
        Booking booking = Booking.builder().hotel(hotel).customer(customer)
                .checkinDate(checkinDate).checkoutDate(checkoutDate).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType).count(count).build());
        bookingRepository.save(booking);
        booking.setPayment(paymentService.savePayment(
                BookingInitiationDTO.builder().totalPrice(new BigDecimal("300")).build(), booking));
        return booking;
    }

    // A guest who checked in on the check-in date
    private Booking stay(LocalDate checkinDate, LocalDate checkoutDate, String roomNumber) {
        Booking booking = book(checkinDate, checkoutDate, findRoom(roomNumber).getRoomType(), 1);
        booking.setStatus(BookingStatus.CHECKED_IN);
        booking.setCheckedInAt(checkinDate.atTime(15, 0));
        roomAssignmentRepository.save(RoomAssignment.builder().booking(booking)
                .roomUnit(roomUnitRepository.findById(unitId(roomNumber)).orElseThrow()).build());
        return booking;
    }

    private List<Long> ids(List<FrontDeskRowDTO> rows) {
        return rows.stream().map(row -> row.getBooking().getId()).toList();
    }

    private RoomStatus statusOf(String roomNumber) {
        return findRoom(roomNumber).getStatus();
    }

    private Long unitId(String roomNumber) {
        return findRoom(roomNumber).getUnitId();
    }

    private RoomBoardRowDTO findRoom(String roomNumber) {
        return housekeepingService.board(hotel.getId(), null, null).getRooms().stream()
                .filter(room -> room.getRoomNumber().equals(roomNumber)).findFirst().orElseThrow();
    }

}
