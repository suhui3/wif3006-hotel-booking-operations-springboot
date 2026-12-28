package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.scheduler.noShowScheduler;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Status changes and the no-show job, at the demo hotel of manager2, staff1 and staff2. The tests are not in a
 * transaction, because the no-show job and the checks for changes at the same time need their own.
 */
@SpringBootTest
class BookingStatusServiceTest {

    private static final String CUSTOMER = "customer1@hotel.com";
    private static final String MANAGER = "manager2@hotel.com";
    private static final String STAFF = "staff1@hotel.com";

    private final List<Long> bookingIds = new ArrayList<>();

    @Autowired
    private BookingService bookingService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private noShowScheduler noShowJob;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate newTransaction;

    @BeforeEach
    void createTransactionTemplate() {
        newTransaction = new TransactionTemplate(transactionManager);
        newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // The other test classes share this database
    @AfterEach
    void deleteBookings() {
        paymentRepository.deleteAll(paymentRepository.findAll().stream()
                .filter(payment -> bookingIds.contains(payment.getBooking().getId())).toList());
        bookingRepository.deleteAllById(bookingIds);
    }

    @Test
    void staffCheckInAndOutAndTheDtoHasTheTimes() {
        Long id = book(0);

        BookingDTO checkedIn = change(id, BookingStatus.CHECKED_IN, STAFF);
        assertEquals(BookingStatus.CHECKED_IN, checkedIn.getStatus());
        assertEquals(BookingStatusTrigger.STAFF, checkedIn.getLastStatusTrigger());
        assertNotNull(checkedIn.getCheckedInAt());
        assertNull(checkedIn.getCheckedOutAt());

        change(id, BookingStatus.CHECKED_OUT, STAFF);
        BookingDTO saved = find(id);
        assertEquals(BookingStatus.CHECKED_OUT, saved.getStatus());
        assertNotNull(saved.getCheckedInAt());
        assertNotNull(saved.getCheckedOutAt());
        assertEquals(saved.getCheckedOutAt(), saved.getStatusChangedAt());
    }

    @Test
    void customerCancelsTheirOwnBooking() {
        Long id = book(5);

        BookingDTO cancelled = change(id, BookingStatus.CANCELLED, CUSTOMER);

        assertEquals(BookingStatus.CANCELLED, cancelled.getStatus());
        assertEquals(BookingStatusTrigger.CUSTOMER, cancelled.getLastStatusTrigger());
        assertNotNull(cancelled.getCancelledAt());
    }

    @Test
    void managerMarksNoShowOnTheCheckinDate() {
        Long id = book(0);

        bookingService.markNoShow(id, userId(MANAGER));

        assertEquals(BookingStatus.NO_SHOW, find(id).getStatus());
        assertEquals(BookingStatusTrigger.MANAGER, find(id).getLastStatusTrigger());
    }

    @Test
    void usersWithoutALinkToTheBookingAreRefused() {
        Long id = book(0);

        for (String username : List.of("customer2@hotel.com", "manager1@hotel.com", "staff3@hotel.com", "admin@hotel.com")) {
            assertThrows(EntityNotFoundException.class, () -> change(id, BookingStatus.CHECKED_IN, username), username);
            assertThrows(EntityNotFoundException.class, () -> bookingService.markNoShow(id, userId(username)), username);
        }
        assertThrows(EntityNotFoundException.class, () -> bookingService.changeStatus(id, BookingStatus.CHECKED_IN, null));
        assertThrows(EntityNotFoundException.class, () -> change(-1L, BookingStatus.CHECKED_IN, STAFF));
        assertEquals(BookingStatus.CONFIRMED, find(id).getStatus());
    }

    @Test
    void rejectedChangeKeepsTheBooking() {
        Long id = book(0);

        assertThrows(IllegalStateException.class, () -> change(id, BookingStatus.CHECKED_IN, MANAGER));
        assertThrows(IllegalStateException.class, () -> change(id, BookingStatus.CANCELLED, CUSTOMER));
        assertThrows(IllegalArgumentException.class, () -> change(id, null, STAFF));

        assertEquals(BookingStatus.CONFIRMED, find(id).getStatus());
        assertNull(find(id).getStatusChangedAt());
    }

    @Test
    void noShowJobRunsTwiceButChangesTheBookingOnce() {
        Long yesterday = book(-1);
        Long today = book(0);
        Long checkedIn = book(-1);
        change(checkedIn, BookingStatus.CHECKED_IN, STAFF);

        noShowJob.detectAndMarkNoShowBookings();
        BookingDTO afterFirstRun = find(yesterday);
        noShowJob.detectAndMarkNoShowBookings();

        assertEquals(BookingStatus.NO_SHOW, afterFirstRun.getStatus());
        assertEquals(BookingStatusTrigger.SCHEDULER, afterFirstRun.getLastStatusTrigger());
        assertEquals(afterFirstRun.getStatusChangedAt(), find(yesterday).getStatusChangedAt());
        assertEquals(BookingStatus.CONFIRMED, find(today).getStatus());
        assertEquals(BookingStatus.CHECKED_IN, find(checkedIn).getStatus());
    }

    @Test
    void jobDoesNotOverwriteACheckInMadeAfterItReadTheBooking() {
        Long id = book(-1);

        assertThrows(OptimisticLockingFailureException.class, () -> newTransaction.executeWithoutResult(job -> {
            assertEquals(BookingStatus.CONFIRMED, bookingRepository.findById(id).orElseThrow().getStatus());
            newTransaction.executeWithoutResult(frontDesk -> change(id, BookingStatus.CHECKED_IN, STAFF));
            bookingService.markNoShow(id, null);
        }));

        assertEquals(BookingStatus.CHECKED_IN, find(id).getStatus());
        assertNotNull(find(id).getCheckedInAt());
    }

    @Test
    void checkInDoesNotOverwriteANoShowMadeAfterTheBookingWasRead() {
        Long id = book(-1);

        assertThrows(OptimisticLockingFailureException.class, () -> newTransaction.executeWithoutResult(frontDesk -> {
            assertEquals(BookingStatus.CONFIRMED, bookingRepository.findById(id).orElseThrow().getStatus());
            newTransaction.executeWithoutResult(job -> bookingService.markNoShow(id, null));
            change(id, BookingStatus.CHECKED_IN, STAFF);
        }));

        assertEquals(BookingStatus.NO_SHOW, find(id).getStatus());
    }

    private BookingDTO change(Long bookingId, BookingStatus newStatus, String username) {
        return bookingService.changeStatus(bookingId, newStatus, userId(username));
    }

    private Long userId(String username) {
        return userRepository.findByUsername(username).getId();
    }

    private BookingDTO find(Long bookingId) {
        return newTransaction.execute(status -> bookingService.findBookingById(bookingId));
    }

    // A confirmed and paid booking of three nights
    private Long book(int daysUntilCheckin) {
        LocalDate checkin = LocalDate.now().plusDays(daysUntilCheckin);
        Long id = newTransaction.execute(status -> {
            Booking booking = Booking.builder()
                    .hotel(hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow())
                    .customer(userRepository.findByUsername(CUSTOMER).getCustomer())
                    .checkinDate(checkin).checkoutDate(checkin.plusDays(3)).build();
            booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SINGLE).count(1).build());
            bookingRepository.save(booking);
            paymentService.savePayment(BookingInitiationDTO.builder().totalPrice(new BigDecimal("300")).build(), booking);
            return booking.getId();
        });
        bookingIds.add(id);
        return id;
    }

}
