package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;

import java.util.List;

public interface BookingService {

    Booking saveBooking(BookingInitiationDTO bookingInitiationDTO, Long customerId);

    /**
     * Saves the booking, its payment and the price of each night together, or nothing at all.
     *
     * @throws edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException if too few rooms are free
     * @throws edu.sabanciuniv.hotelbookingapp.exception.PriceChangedException if the total is not the current price
     */
    BookingDTO confirmBooking(BookingInitiationDTO bookingInitiationDTO, Long customerId);

    BookingDTO confirmBooking(BookingInitiationDTO bookingInitiationDTO, Long userId, long points);

    List<BookingDTO> findAllBookings();

    BookingDTO findBookingById(Long bookingId);

    List<BookingDTO> findBookingsByCustomerId(Long customerId);

    BookingDTO findBookingByIdAndCustomerId(Long bookingId, Long customerId);

    List<BookingDTO> findBookingsByManagerId(Long managerId);

    BookingDTO findBookingByIdAndManagerId(Long bookingId, Long managerId);

    BookingDTO mapBookingModelToBookingDto(Booking booking);

    BookingDTO changeStatus(Long bookingId, Long actorUserId, BookingStatus newStatus);

    boolean markNoShowByScheduler(Long bookingId);

    List<BookingStatus> getAllowedNextStatusesForManager(BookingStatus currentStatus);

    List<BookingDTO> findByHotelAndStatus(Long hotelId, BookingStatus status);
}
