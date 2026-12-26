package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.MonthlyAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Calculates free rooms as numbered rooms - out of order - booked. Nothing is stored,
 * so a new, cancelled or no-show booking changes the result immediately.
 */
public interface AvailabilityService {

    /**
     * Free rooms of a type on one night.
     */
    int availableUnits(Long hotelId, RoomType roomType, LocalDate night);

    /**
     * Rooms of a type that are free on every night of the stay. The check-out night is not part of the stay.
     *
     * @throws IllegalArgumentException if the check-out date is not after the check-in date
     */
    int availableForStay(Long hotelId, RoomType roomType, LocalDate checkinDate, LocalDate checkoutDate);

    /**
     * Free rooms of a type on every night from "from" up to, but not including, "to", in date order.
     */
    Map<LocalDate, Integer> freeRoomsPerNight(Long hotelId, RoomType roomType, LocalDate from, LocalDate to);

    /**
     * Free rooms for each night of a month, for the hotel's manager.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the manager does not own the hotel
     */
    MonthlyAvailabilityDTO monthlyAvailability(Long hotelId, Long managerId, YearMonth month);

    /**
     * Final check before a booking is saved. It locks the hotel until the caller's transaction ends, so that
     * two customers cannot book the same last room.
     * <p>
     * Call it inside a transaction, before any other query and before the booking is saved. An earlier query
     * makes MySQL read old data after the wait for the lock, and a saved booking would count against itself.
     *
     * @throws edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException if too few rooms are free
     */
    void requireAvailable(Long hotelId, LocalDate checkinDate, LocalDate checkoutDate, List<RoomSelectionDTO> roomSelections);

}
