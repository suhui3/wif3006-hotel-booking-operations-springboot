package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomDTO {

    private Long id;

    private Long hotelId;

    private RoomType roomType;

    @NotNull(message = "Room count cannot be empty")
    @PositiveOrZero(message = "Room count must be 0 or more")
    @Max(value = 1000, message = "Room count must be 1000 or less")
    private Integer roomCount;

    @NotNull(message = "Price cannot be empty")
    @PositiveOrZero(message = "Price per night must be 0 or more")
    private Double pricePerNight;

    @AssertTrue(message = "Price per night must be above 0 when the hotel has rooms of this type")
    public boolean isPriceSetForRooms() {
        // Missing values are reported by @NotNull on the fields themselves
        return roomCount == null || pricePerNight == null || roomCount <= 0 || pricePerNight > 0;
    }

}
