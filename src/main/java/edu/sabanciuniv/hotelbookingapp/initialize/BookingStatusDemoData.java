package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.RoomUnit;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Demo data for Module 3: one paid booking in each status (UC-11), and a confirmed booking whose check-in date has
 * passed, for the no-show job (UC-15). TestDataInitializer calls it once, in its transaction. All dates are counted
 * from the day the database was created.
 */
@Component
@RequiredArgsConstructor
public class BookingStatusDemoData {

    private static final RoomType ROOM_TYPE = RoomType.SINGLE;

    private final BookingRepository bookingRepository;
    private final PaymentService paymentService;
    private final PricingService pricingService;
    private final RoomUnitService roomUnitService;
    private final RoomUnitRepository roomUnitRepository;
    private final RoomAssignmentRepository roomAssignmentRepository;

    void create(Customer customer, Hotel hotel) {
        LocalDate today = LocalDate.now();

        // Can be cancelled with a full refund for a few more days
        book(customer, hotel, today.plusDays(5), today.plusDays(7));

        // Too late for a refund
        book(customer, hotel, today.plusDays(1), today.plusDays(2));

        // Not checked in yesterday, so the no-show job changes this one
        book(customer, hotel, today.minusDays(1), today.plusDays(2));

        Booking checkedIn = book(customer, hotel, today.minusDays(1), today.plusDays(2));
        checkedIn.setCheckedInAt(today.minusDays(1).atTime(15, 0));
        setStatus(checkedIn, BookingStatus.CHECKED_IN, BookingStatusTrigger.STAFF, checkedIn.getCheckedInAt());
        roomAssignmentRepository.save(RoomAssignment.builder().booking(checkedIn).roomUnit(findFirstUnit(hotel)).build());

        Booking checkedOut = book(customer, hotel, today.minusDays(5), today.minusDays(3));
        checkedOut.setCheckedInAt(today.minusDays(5).atTime(15, 0));
        checkedOut.setCheckedOutAt(today.minusDays(3).atTime(11, 0));
        setStatus(checkedOut, BookingStatus.CHECKED_OUT, BookingStatusTrigger.STAFF, checkedOut.getCheckedOutAt());

        Booking cancelled = book(customer, hotel, today.plusDays(10), today.plusDays(12));
        cancelled.setCancelledAt(today.minusDays(1).atTime(10, 0));
        setStatus(cancelled, BookingStatus.CANCELLED, BookingStatusTrigger.CUSTOMER, cancelled.getCancelledAt());
        paymentService.refund(cancelled.getPayment(), cancelled.getPayment().getTotalPrice());
        cancelled.getPayment().setRefundedAt(cancelled.getCancelledAt());

        Booking noShow = book(customer, hotel, today.minusDays(3), today.minusDays(1));
        setStatus(noShow, BookingStatus.NO_SHOW, BookingStatusTrigger.SCHEDULER, today.minusDays(2).atTime(1, 0));
    }

    // Not BookingService.confirmBooking, because it rejects check-in dates in the past
    private Booking book(Customer customer, Hotel hotel, LocalDate checkinDate, LocalDate checkoutDate) {
        StayQuoteDTO quote = pricingService.quote(hotel.getId(), checkinDate, checkoutDate,
                List.of(new RoomSelectionDTO(ROOM_TYPE, 1)));

        Booking booking = Booking.builder().customer(customer).hotel(hotel)
                .checkinDate(checkinDate).checkoutDate(checkoutDate).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(ROOM_TYPE).count(1).build());
        bookingRepository.save(booking);
        booking.setPayment(paymentService.savePayment(
                BookingInitiationDTO.builder().totalPrice(quote.getTotal()).build(), booking));
        pricingService.saveNightPrices(booking.getId(), quote);
        return booking;
    }

    // Not BookingService.changeStatus, because it allows changes only on the right dates and saves the current time
    private void setStatus(Booking booking, BookingStatus status, BookingStatusTrigger trigger, LocalDateTime changedAt) {
        booking.setStatus(status);
        booking.setLastStatusTrigger(trigger);
        booking.setStatusChangedAt(changedAt);
    }

    private RoomUnit findFirstUnit(Hotel hotel) {
        Long unitId = roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomType() == ROOM_TYPE)
                .findFirst().orElseThrow().getId();
        return roomUnitRepository.getReferenceById(unitId);
    }

}
