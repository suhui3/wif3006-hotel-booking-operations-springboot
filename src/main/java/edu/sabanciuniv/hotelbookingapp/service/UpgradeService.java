package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.UpgradeSuggestionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Suggests a higher room type when the requested one is sold out.
 */
public interface UpgradeService {

    /**
     * The nearest higher room type with enough free rooms on every night of the stay, and the price difference.
     * Empty if there is none. Nothing is reserved: the rooms are checked again when the booking is confirmed.
     *
     * @throws IllegalArgumentException if the check-out date is not after the check-in date, the quantity is below 1,
     *                                  the hotel does not offer the requested type,
     *                                  or the requested type is not sold out
     */
    Optional<UpgradeSuggestionDTO> suggest(Long hotelId, RoomType requestedType, int quantity,
                                           LocalDate checkinDate, LocalDate checkoutDate);

}
