package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.dto.AddressDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelSearchCriteria;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomTypeAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.*;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class HotelSearchServiceImpl implements HotelSearchService {

    private final HotelRepository hotelRepository;
    private final AddressService addressService;
    private final AvailabilityService availabilityService;
    private final PricingService pricingService;
    private final HotelRankingService hotelRankingService;

    @Override
    public List<HotelAvailabilityDTO> findAvailableHotelsByCityAndDate(String city, LocalDate checkinDate, LocalDate checkoutDate) {
        return findAvailableHotelsByCityAndDate(city, checkinDate, checkoutDate, false);
    }

    @Override
    public List<HotelAvailabilityDTO> findAvailableHotelsByCityAndDate(
            String city, LocalDate checkinDate, LocalDate checkoutDate, boolean recommended) {
        return findAvailableHotelsByCityAndDate(
                city, checkinDate, checkoutDate, recommended, null);
    }

    @Override
    public List<HotelAvailabilityDTO> findAvailableHotelsByCityAndDate(
            String city, LocalDate checkinDate, LocalDate checkoutDate,
            boolean recommended, HotelSearchCriteria criteria) {
        validateCheckinAndCheckoutDates(checkinDate, checkoutDate);

        log.info("Attempting to find hotels in {} with available rooms from {} to {}", city, checkinDate, checkoutDate);

        List<HotelAvailabilityDTO> hotels = hotelRepository.findHotelsByCity(city).stream()
                .map(hotel -> mapHotelToHotelAvailabilityDto(hotel, checkinDate, checkoutDate))
                .filter(hotel -> hotel.getRoomTypes().stream().anyMatch(roomType -> roomType.getAvailableRooms() > 0))
                .collect(Collectors.toList());

        hotelRankingService.enrichWithReviewData(hotels);
        applyCriteria(hotels, criteria);
        if (recommended || "recommended".equalsIgnoreCase(criteriaSort(criteria))) {
            if (!hotelRankingService.hasValidConfiguration()) {
                log.warn("Recommended ranking settings are invalid; keeping the existing search order");
            } else {
                hotelRankingService.rankRecommended(hotels);
            }
            if (hotelRankingService.hasValidConfiguration()
                    && hotels.stream().anyMatch(hotel -> hotel.getWeightedRecommendedScore() == null)) {
                hotels.sort(Comparator.comparing(HotelAvailabilityDTO::getAverageRating,
                        Comparator.nullsLast(Comparator.reverseOrder())));
            }
        }

        log.info("Successfully found {} hotels with available rooms", hotels.size());
        return hotels;
    }

    private void applyCriteria(List<HotelAvailabilityDTO> hotels, HotelSearchCriteria criteria) {
        if (criteria == null) {
            return;
        }
        if (criteria.getMinPrice() != null) {
            hotels.removeIf(hotel -> hotel.getStayPrice().compareTo(criteria.getMinPrice()) < 0);
        }
        if (criteria.getMaxPrice() != null) {
            hotels.removeIf(hotel -> hotel.getStayPrice().compareTo(criteria.getMaxPrice()) > 0);
        }
        if (criteria.getMinimumRating() != null) {
            hotels.removeIf(hotel -> hotel.getAverageRating() == null
                    || hotel.getAverageRating() < criteria.getMinimumRating());
        }

        String sort = criteriaSort(criteria);
        if ("price-low".equalsIgnoreCase(sort)) {
            hotels.sort(Comparator.comparing(HotelAvailabilityDTO::getStayPrice));
        } else if ("price-high".equalsIgnoreCase(sort)) {
            hotels.sort(Comparator.comparing(HotelAvailabilityDTO::getStayPrice).reversed());
        } else if ("rating".equalsIgnoreCase(sort)) {
            hotels.sort(Comparator.comparing(HotelAvailabilityDTO::getAverageRating,
                    Comparator.nullsLast(Comparator.reverseOrder())));
        }
    }

    private String criteriaSort(HotelSearchCriteria criteria) {
        return criteria == null ? null : criteria.getSort();
    }

    @Override
    public HotelAvailabilityDTO findAvailableHotelById(Long hotelId, LocalDate checkinDate, LocalDate checkoutDate) {
        validateCheckinAndCheckoutDates(checkinDate, checkoutDate);

        log.info("Attempting to find hotel with ID {} with available rooms from {} to {}", hotelId, checkinDate, checkoutDate);

        Optional<Hotel> hotelOptional = hotelRepository.findById(hotelId);
        if (hotelOptional.isEmpty()) {
            log.error("No hotel found with ID: {}", hotelId);
            throw new EntityNotFoundException("Hotel not found");
        }

        Hotel hotel = hotelOptional.get();
        HotelAvailabilityDTO hotelAvailabilityDTO =
                mapHotelToHotelAvailabilityDto(hotel, checkinDate, checkoutDate);
        hotelRankingService.enrichWithReviewData(List.of(hotelAvailabilityDTO));
        return hotelAvailabilityDTO;
    }


    @Override
    public HotelAvailabilityDTO mapHotelToHotelAvailabilityDto(Hotel hotel, LocalDate checkinDate, LocalDate checkoutDate) {
        // Room types without rooms or without a price are not offered by the hotel, so customers do not see them
        List<RoomTypeAvailabilityDTO> roomTypes = hotel.getRooms().stream()
                .filter(room -> room.getRoomCount() > 0 && room.getPricePerNight() > 0)
                .sorted(Comparator.comparing(Room::getRoomType))
                .map(room -> mapRoomToRoomTypeAvailabilityDto(hotel.getId(), room, checkinDate, checkoutDate))
                .collect(Collectors.toList());

        AddressDTO addressDTO = addressService.mapAddressToAddressDto(hotel.getAddress());

        return HotelAvailabilityDTO.builder()
                .id(hotel.getId())
                .name(hotel.getName())
                .addressDTO(addressDTO)
                .roomTypes(roomTypes)
                .build();
    }

    private RoomTypeAvailabilityDTO mapRoomToRoomTypeAvailabilityDto(Long hotelId, Room room, LocalDate checkinDate, LocalDate checkoutDate) {
        StayQuoteDTO quote = pricingService.quote(hotelId, checkinDate, checkoutDate,
                List.of(new RoomSelectionDTO(room.getRoomType(), 1)));

        return RoomTypeAvailabilityDTO.builder()
                .roomType(room.getRoomType())
                .capacity(room.getRoomType().getCapacity())
                .availableRooms(availabilityService.availableForStay(hotelId, room.getRoomType(), checkinDate, checkoutDate))
                .pricePerNight(room.getPricePerNight())
                .stayPrice(quote.getTotal())
                .nightPrices(quote.getLines())
                .build();
    }

    private void validateCheckinAndCheckoutDates(LocalDate checkinDate, LocalDate checkoutDate) {
        if (checkinDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past");
        }
        if (checkoutDate.isBefore(checkinDate.plusDays(1))) {
            throw new IllegalArgumentException("Check-out date must be after check-in date");
        }
    }

}