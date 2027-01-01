package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Shared, read-only Booking Data component (D7). Modules 2 and 3 both use it, so neither depends on the other.
 * The date ranges include only bookings whose status holds rooms, and not the "to" date, like a check-out date.
 */
public interface BookingQueryService {

    /**
     * Number of booked rooms for every night, in date order. A night without bookings has 0.
     */
    Map<LocalDate, Integer> bookedRoomsPerNight(Long hotelId, RoomType roomType, LocalDate from, LocalDate to);

    /**
     * Bookings that hold rooms of this type on at least one of the nights, earliest check-in first.
     */
    List<BookingSummaryDTO> bookingsHoldingRooms(Long hotelId, RoomType roomType, LocalDate from, LocalDate to);

    /**
     * Whether a guest is checked in to this numbered room now. After check-out the room is no longer occupied.
     */
    boolean isRoomOccupied(Long roomUnitId);

    boolean isBookingInStatus(Long bookingId, Long customerId, BookingStatus status);

    /**
     * Whether the hotel has any booking, also a past or cancelled one.
     */
    boolean hasBookings(Long hotelId);

}
