package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * The room status board of one hotel.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomBoardDTO {

    // All rooms of the hotel, also those hidden by a filter
    private int totalRooms;

    private Map<RoomStatus, Integer> roomsPerStatus;

    // Only the rooms that match the filter
    private List<RoomBoardRowDTO> rooms;

}
