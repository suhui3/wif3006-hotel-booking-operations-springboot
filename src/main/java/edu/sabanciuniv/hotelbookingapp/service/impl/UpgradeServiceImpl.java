package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.UpgradeSuggestionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.RoomRepository;
import edu.sabanciuniv.hotelbookingapp.service.AvailabilityService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import edu.sabanciuniv.hotelbookingapp.service.UpgradeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UpgradeServiceImpl implements UpgradeService {

    private final RoomRepository roomRepository;
    private final AvailabilityService availabilityService;
    private final PricingService pricingService;

    @Override
    public Optional<UpgradeSuggestionDTO> suggest(Long hotelId, RoomType requestedType, int quantity,
                                                  LocalDate checkinDate, LocalDate checkoutDate) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Select at least one room");
        }
        if (!isOffered(hotelId, requestedType)) {
            throw new IllegalArgumentException("This hotel has no " + requestedType.getDisplayName() + " rooms");
        }
        if (hasEnoughRooms(hotelId, requestedType, 1, checkinDate, checkoutDate)) {
            throw new IllegalArgumentException(requestedType.getDisplayName()
                    + " rooms are not sold out for these dates. You can select them below.");
        }

        return requestedType.nextHigherTypes().stream()
                .filter(type -> isOffered(hotelId, type) && hasEnoughRooms(hotelId, type, quantity, checkinDate, checkoutDate))
                .findFirst()
                .map(upgradeType -> buildSuggestion(hotelId, requestedType, upgradeType, quantity, checkinDate, checkoutDate));
    }

    private UpgradeSuggestionDTO buildSuggestion(Long hotelId, RoomType requestedType, RoomType upgradeType, int quantity,
                                                 LocalDate checkinDate, LocalDate checkoutDate) {
        StayQuoteDTO requested = pricingService.quote(hotelId, checkinDate, checkoutDate,
                List.of(new RoomSelectionDTO(requestedType, quantity)));
        StayQuoteDTO upgrade = pricingService.quote(hotelId, checkinDate, checkoutDate,
                List.of(new RoomSelectionDTO(upgradeType, quantity)));

        return UpgradeSuggestionDTO.builder()
                .requestedType(requestedType)
                .upgradeType(upgradeType)
                .quantity(quantity)
                .requestedPrice(requested.getTotal())
                .upgradePrice(upgrade.getTotal())
                .priceDifference(upgrade.getTotal().subtract(requested.getTotal()))
                .upgradeNightPrices(upgrade.getLines())
                .build();
    }

    // Same rule as the hotel page: a type without rooms or without a price is not offered
    private boolean isOffered(Long hotelId, RoomType roomType) {
        return roomRepository.findByHotel_IdAndRoomType(hotelId, roomType)
                .filter(room -> room.getRoomCount() > 0 && room.getPricePerNight() > 0)
                .isPresent();
    }

    private boolean hasEnoughRooms(Long hotelId, RoomType roomType, int quantity, LocalDate checkinDate, LocalDate checkoutDate) {
        return availabilityService.availableForStay(hotelId, roomType, checkinDate, checkoutDate) >= quantity;
    }

}
