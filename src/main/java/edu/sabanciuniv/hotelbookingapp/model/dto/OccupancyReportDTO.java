package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.YearMonth;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OccupancyReportDTO {

    private Long hotelId;

    private String hotelName;

    private YearMonth month;

    // True for a future month: the figures are the bookings made so far
    private boolean onTheBooks;

    private OccupancyFiguresDTO hotelFigures;

    // Only the room types with rooms or bookings, lowest rank first
    private List<Row> rows;

    // Sold room-nights of bookings made before night prices were stored. Their revenue is missing from the report.
    private long roomNightsWithoutPrice;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Row {

        private RoomType roomType;

        private OccupancyFiguresDTO figures;

    }

}
