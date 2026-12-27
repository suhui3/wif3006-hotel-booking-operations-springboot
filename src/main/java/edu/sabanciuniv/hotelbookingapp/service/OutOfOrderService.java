package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Puts numbered rooms out of order. A blocked room is not available from its start date up to, but not including,
 * its end date, the day it is back in service.
 */
public interface OutOfOrderService {

    /**
     * Blocks a room. It locks the hotel like AvailabilityService.requireAvailable, so that a customer cannot book
     * the same last room at that moment. Do not run a query before it in the same transaction.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the manager does not own the hotel
     * @throws IllegalArgumentException if a value is invalid, the room is already blocked on one of the nights,
     *         or a guest is checked in to the room now, even if the block starts after the stay
     * @throws edu.sabanciuniv.hotelbookingapp.exception.RoomNeededForBookingsException if the bookings need the room
     */
    OutOfOrderBlockDTO blockRoom(Long hotelId, Long managerId, Long unitId, LocalDate startDate, LocalDate endDate, String reason);

    /**
     * Deletes a block that starts today or later. A block that started earlier ends today instead, because the
     * occupancy report needs its past nights. In both cases the room is free again from tonight.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the manager does not own the hotel
     * @throws IllegalArgumentException if the block does not exist or has already ended
     */
    void removeBlock(Long hotelId, Long managerId, Long blockId);

    /**
     * Blocks that have not ended yet, earliest first.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the manager does not own the hotel
     */
    List<OutOfOrderBlockDTO> findCurrentAndLaterBlocks(Long hotelId, Long managerId);

    /**
     * IDs of the rooms that are out of order on at least one night. The "to" date is not included, so for
     * tonight use today and tomorrow.
     */
    Set<Long> blockedUnitIds(Long hotelId, LocalDate from, LocalDate to);

}
