package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.RoomBoardDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

/**
 * The room status board and room cleaning (UC-19 and UC-20). The hotel ID must be the hotel of the logged-in staff
 * member, from StaffService.findHotelIdByUserId.
 */
public interface HousekeepingService {

    /**
     * Today's status of every numbered room of the hotel.
     *
     * @param status   only show rooms with this status, or null for all
     * @param roomType only show rooms of this type, or null for all
     */
    RoomBoardDTO board(Long hotelId, RoomStatus status, RoomType roomType);

    /**
     * Changes a room from Dirty to Clean.
     *
     * @return the room number
     * @throws IllegalArgumentException if the room is not in this hotel, or the board does not show it as Dirty
     */
    String markClean(Long hotelId, Long unitId);

}
