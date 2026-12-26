package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyAvailabilityDTO {

    private YearMonth month;

    private List<LocalDate> nights;

    // Only the room types this hotel offers, lowest rank first
    private List<Row> rows;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Row {

        private RoomType roomType;

        private int numberedRooms;

        // One value for each night of the month
        private List<Integer> freeRooms;

    }

}
