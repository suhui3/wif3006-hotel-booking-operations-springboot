package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewEligibilityDTO {

    private boolean eligible;
    private boolean alreadyReviewed;
    private ReviewDTO existingReview;
    private String message;
}
