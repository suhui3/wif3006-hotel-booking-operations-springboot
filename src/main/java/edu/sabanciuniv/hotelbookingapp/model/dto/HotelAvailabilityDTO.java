package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.Builder;
import lombok.Data;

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

}
