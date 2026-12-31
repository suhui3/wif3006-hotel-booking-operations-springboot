package edu.sabanciuniv.hotelbookingapp.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * One page of the reviews of a hotel, newest first.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewPageDTO {

    private List<ReviewDTO> reviews;

    // The first page is 1
    private int page;

    // 0 if there are no reviews
    private int totalPages;

}
