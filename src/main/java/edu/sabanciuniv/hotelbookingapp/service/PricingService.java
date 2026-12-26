package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;

import java.time.LocalDate;
import java.util.List;

/**
 * Prices a stay with the hotel's pricing rules. The total always comes from here, never from the browser.
 */
public interface PricingService {

    /**
     * The price of each night and the total. The check-out night is not part of the stay. Room types with a count
     * of 0 are left out. The quote does not check whether the rooms are free, see AvailabilityService.
     *
     * @throws IllegalArgumentException if the check-out date is not after the check-in date, a count is negative,
     *                                  or the hotel has no price for a selected room type
     */
    StayQuoteDTO quote(Long hotelId, LocalDate checkinDate, LocalDate checkoutDate, List<RoomSelectionDTO> roomSelections);

}
