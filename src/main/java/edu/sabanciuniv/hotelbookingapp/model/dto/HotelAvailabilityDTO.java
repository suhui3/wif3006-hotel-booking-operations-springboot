package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Data
@Builder
public class HotelAvailabilityDTO {

    private Long id;

    private String name;

    private AddressDTO addressDTO;

    // Only the room types this hotel offers, lowest rank first
    private List<RoomTypeAvailabilityDTO> roomTypes;

    private Double averageRating;

    private long reviewCount;

    private Double weightedRecommendedScore;

    /**
     * The price UC-21 filters and sorts by: one room of the cheapest room type that is still available, for the whole
     * stay. Null if every room type is sold out.
     */
    public BigDecimal getStayPrice() {
        return roomTypes.stream()
                .filter(roomType -> roomType.getAvailableRooms() > 0)
                .map(RoomTypeAvailabilityDTO::getStayPrice)
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

}
