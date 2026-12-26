package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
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
     * @throws IllegalArgumentException if the check-out date is not after the check-in date, a room type is missing,
     *                                  a count is negative,
     *                                  or the hotel has no price for a selected room type
     */
    StayQuoteDTO quote(Long hotelId, LocalDate checkinDate, LocalDate checkoutDate, List<RoomSelectionDTO> roomSelections);

    /**
     * Stores the price of each night with a new booking. Call it in the transaction that saves the booking,
     * so that a booking never exists without its night prices.
     */
    void saveNightPrices(Long bookingId, StayQuoteDTO quote);

    /**
     * The price of each night as it was when the booking was made: lowest room type first, then by date. Empty for
     * a booking made before night prices were stored. The caller checks that the user may see the booking.
     */
    List<NightPriceDTO> findNightPrices(Long bookingId);

}
