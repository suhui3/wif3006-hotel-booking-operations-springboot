package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;

/**
 * The pricing rules that a manager sets for a hotel.
 */
public interface PricingSettingsService {

    /**
     * The rules used to price a stay. A hotel without saved rules gets no surcharges and no discount.
     */
    PricingSettingsDTO findSettings(Long hotelId);

    /**
     * Saves the percentages and replaces all peak seasons of the hotel. If any value is invalid, nothing is saved.
     * The long-stay minimum is not changed.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the manager does not own the hotel
     * @throws edu.sabanciuniv.hotelbookingapp.exception.InvalidPricingException if a value is invalid or seasons overlap
     */
    void saveSettings(Long hotelId, Long managerId, PricingSettingsDTO settings);

}
