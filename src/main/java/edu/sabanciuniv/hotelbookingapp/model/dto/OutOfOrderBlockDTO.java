package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutOfOrderBlockDTO {

    private Long id;

    private Long unitId;

    private String roomNumber;

    private RoomType roomType;

    private LocalDate startDate;

    // The day the room is back in service, so its first free night
    private LocalDate endDate;

    private String reason;

}
