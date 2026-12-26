package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.PricingCalculator;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.RoomRepository;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import edu.sabanciuniv.hotelbookingapp.service.PricingSettingsService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class PricingServiceImpl implements PricingService {

    private final RoomRepository roomRepository;
    private final PricingSettingsService pricingSettingsService;
    private final PricingCalculator pricingCalculator;

    @Override
    @Transactional
    public StayQuoteDTO quote(Long hotelId, LocalDate checkinDate, LocalDate checkoutDate, List<RoomSelectionDTO> roomSelections) {
        if (!checkoutDate.isAfter(checkinDate)) {
            throw new IllegalArgumentException("Check-out date must be after check-in date");
        }

        // Add up the selections first, in case the same room type was sent twice
        Map<RoomType, Integer> quantities = new TreeMap<>();
        for (RoomSelectionDTO selection : roomSelections) {
            if (selection.getCount() < 0) {
                throw new IllegalArgumentException("The number of rooms cannot be negative");
            }
            if (selection.getCount() > 0) {
                quantities.merge(selection.getRoomType(), selection.getCount(), Math::addExact);
            }
        }

        PricingSettingsDTO settings = pricingSettingsService.findSettings(hotelId);
        List<NightPriceDTO> lines = new ArrayList<>();
        quantities.forEach((roomType, quantity) -> lines.addAll(pricingCalculator.priceNights(
                roomType, quantity, findBasePrice(hotelId, roomType), checkinDate, checkoutDate, settings)));

        BigDecimal total = lines.stream().map(NightPriceDTO::getAmount).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new StayQuoteDTO(hotelId, checkinDate, checkoutDate, lines, total);
    }

    private BigDecimal findBasePrice(Long hotelId, RoomType roomType) {
        return roomRepository.findByHotel_IdAndRoomType(hotelId, roomType)
                .map(Room::getPricePerNight)
                .filter(price -> price > 0)
                .map(BigDecimal::valueOf)
                .orElseThrow(() -> new IllegalArgumentException("This hotel has no price for " + roomType.getDisplayName() + " rooms"));
    }

}
