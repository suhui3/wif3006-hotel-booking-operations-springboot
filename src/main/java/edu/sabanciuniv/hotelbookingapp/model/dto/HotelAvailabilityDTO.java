package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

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

    public BigDecimal getStayPrice() {
        if (roomTypes == null || roomTypes.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return roomTypes.stream()
                .map(RoomTypeAvailabilityDTO::getStayPrice)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
    }

}
