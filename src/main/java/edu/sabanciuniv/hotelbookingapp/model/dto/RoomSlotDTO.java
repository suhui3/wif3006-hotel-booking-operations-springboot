package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * One booked room at check-in, with the numbered rooms that staff can choose for it.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomSlotDTO {

    private RoomType roomType;

    private List<RoomUnitDTO> readyRooms;

}
