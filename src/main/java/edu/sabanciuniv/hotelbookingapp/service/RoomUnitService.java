package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

import java.util.List;
import java.util.Map;

public interface RoomUnitService {

    /**
     * Creates the numbered rooms of a new hotel.
     */
    void createInitialUnits(Long hotelId, Map<RoomType, Integer> roomCounts);

    /**
     * Adds rooms with the given numbers. If one number is rejected, no room is added.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the manager does not own the hotel
     * @throws IllegalArgumentException if a number is invalid or already used, or the room type has no price
     */
    List<RoomUnitDTO> addUnits(Long hotelId, Long managerId, RoomType roomType, List<String> roomNumbers);

    /**
     * All rooms of a hotel, by room type and then room number.
     */
    List<RoomUnitDTO> findUnits(Long hotelId);

    /**
     * The caller must check that the user may change this room.
     */
    void updateHousekeepingStatus(Long unitId, HousekeepingStatus status);

}
