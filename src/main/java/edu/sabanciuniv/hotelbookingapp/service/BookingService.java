package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;

import java.util.List;

public interface BookingService {

    Booking saveBooking(BookingInitiationDTO bookingInitiationDTO, Long customerId);

    /**
     * Saves the booking, its payment and the price of each night together, or nothing at all.
     *
     * @param points the loyalty points to redeem, or 0
     * @throws edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException if too few rooms are free
     * @throws edu.sabanciuniv.hotelbookingapp.exception.PriceChangedException if the total is not the current price
     * @throws edu.sabanciuniv.hotelbookingapp.exception.PaymentDeclinedException if the payment is declined
     */
    BookingDTO confirmBooking(BookingInitiationDTO bookingInitiationDTO, Long userId, long points, PaymentDetailsDTO paymentDetails);

    List<BookingDTO> findAllBookings();

    BookingDTO findBookingById(Long bookingId);

    List<BookingDTO> findBookingsByCustomerId(Long customerId);

    BookingDTO findBookingByIdAndCustomerId(Long bookingId, Long customerId);

    List<BookingDTO> findBookingsByManagerId(Long managerId);

    BookingDTO findBookingByIdAndManagerId(Long bookingId, Long managerId);

    BookingDTO mapBookingModelToBookingDto(Booking booking);

    /**
     * Changes the status for the customer of the booking, or for a manager or staff member of its hotel.
     * Who may make which change, and when, is in BookingStatusRules.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the booking does not exist or is not theirs
     * @throws IllegalStateException if the change is not allowed
     * @throws org.springframework.dao.OptimisticLockingFailureException if someone else changed the booking meanwhile
     */
    BookingDTO changeStatus(Long bookingId, BookingStatus newStatus, Long actorUserId);

    /**
     * Marks a booking as no-show, with the same checks and exceptions as changeStatus.
     *
     * @param managerUserId the manager's user id, or null for the daily job
     */
    void markNoShow(Long bookingId, Long managerUserId);

    /**
     * The statuses a manager can choose today.
     */
    List<BookingStatus> getAllowedNextStatusesForManager(BookingDTO booking);

    List<BookingDTO> findByHotelAndStatus(Long hotelId, BookingStatus status);
}
