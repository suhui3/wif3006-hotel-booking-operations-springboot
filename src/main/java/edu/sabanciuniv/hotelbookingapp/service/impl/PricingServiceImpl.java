package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.PricingCalculator;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.BookingNightPrice;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingNightPriceRepository;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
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
    private final BookingRepository bookingRepository;
    private final BookingNightPriceRepository bookingNightPriceRepository;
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
            if (selection.getRoomType() == null) {
                throw new IllegalArgumentException("Room type is missing");
            }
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

    @Override
    @Transactional(Transactional.TxType.MANDATORY)
    public void saveNightPrices(Long bookingId, StayQuoteDTO quote) {
        Booking booking = bookingRepository.getReferenceById(bookingId);
        bookingNightPriceRepository.saveAll(quote.getLines().stream()
                .map(line -> BookingNightPrice.builder()
                        .booking(booking)
                        .night(line.getNight())
                        .roomType(line.getRoomType())
                        .quantity(line.getQuantity())
                        .baseRate(line.getBaseRate())
                        .adjustment(line.getAdjustment())
                        .amount(line.getAmount())
                        .build())
                .toList());
    }

    @Override
    @Transactional
    public List<NightPriceDTO> findNightPrices(Long bookingId) {
        // Saved in the order of the quote, so the IDs give the same order
        return bookingNightPriceRepository.findByBooking_IdOrderById(bookingId).stream()
                .map(price -> new NightPriceDTO(price.getNight(), price.getRoomType(), price.getQuantity(),
                        price.getBaseRate(), price.getAdjustment(), price.getAmount()))
                .toList();
    }

    private BigDecimal findBasePrice(Long hotelId, RoomType roomType) {
        return roomRepository.findByHotel_IdAndRoomType(hotelId, roomType)
                .map(Room::getPricePerNight)
                .filter(price -> price > 0)
                .map(BigDecimal::valueOf)
                .orElseThrow(() -> new IllegalArgumentException("This hotel has no price for " + roomType.getDisplayName() + " rooms"));
    }

}
