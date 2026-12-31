package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Address;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelSearchCriteria;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomTypeAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.HotelSearchServiceImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HotelSearchCriteriaTest {

    @Test
    void appliesPriceAndRatingFiltersAndSortsByPrice() {
        HotelRepository hotelRepository = mock(HotelRepository.class);
        AddressService addressService = mock(AddressService.class);
        AvailabilityService availabilityService = mock(AvailabilityService.class);
        PricingService pricingService = mock(PricingService.class);
        HotelRankingService rankingService = mock(HotelRankingService.class);

        Hotel expensive = hotel(1L, "Expensive", 300);
        Hotel cheap = hotel(2L, "Cheap", 100);
        Hotel unrated = hotel(3L, "Unrated", 80);
        when(hotelRepository.findHotelsByCity("Istanbul"))
                .thenReturn(List.of(expensive, cheap, unrated));
        when(addressService.mapAddressToAddressDto(any()))
                .thenReturn(edu.sabanciuniv.hotelbookingapp.model.dto.AddressDTO.builder().build());
        when(availabilityService.availableForStay(anyLong(), any(RoomType.class), any(), any()))
                .thenReturn(1);
        when(pricingService.quote(anyLong(), any(), any(), anyList()))
                .thenAnswer(invocation -> StayQuoteDTO.builder()
                        .total(BigDecimal.valueOf(
                                invocation.<Long>getArgument(0).equals(1L)
                                        ? 300
                                        : invocation.<Long>getArgument(0).equals(2L) ? 100 : 80))
                        .lines(List.of())
                        .build());
        HotelSearchServiceImpl service = new HotelSearchServiceImpl(
                hotelRepository, addressService, availabilityService, pricingService, rankingService);
        org.mockito.Mockito.doAnswer(invocation -> {
            List<HotelAvailabilityDTO> hotels = invocation.getArgument(0);
            hotels.forEach(hotel -> {
                if (hotel.getId().equals(1L)) {
                    hotel.setAverageRating(5.0);
                    hotel.setReviewCount(10);
                } else if (hotel.getId().equals(2L)) {
                    hotel.setAverageRating(4.0);
                    hotel.setReviewCount(10);
                }
            });
            return null;
        }).when(rankingService).enrichWithReviewData(any());

        HotelSearchCriteria criteria = HotelSearchCriteria.builder()
                .maxPrice(new BigDecimal("250"))
                .minimumRating(4.0)
                .sort("price-low")
                .build();

        List<HotelAvailabilityDTO> hotels = service.findAvailableHotelsByCityAndDate(
                "Istanbul", LocalDate.now().plusDays(1), LocalDate.now().plusDays(2),
                false, criteria);

        assertEquals(List.of(2L), hotels.stream().map(HotelAvailabilityDTO::getId).toList());
    }

    @Test
    void theStayPriceIgnoresSoldOutRoomTypes() {
        RoomTypeAvailabilityDTO soldOut = RoomTypeAvailabilityDTO.builder().availableRooms(0).stayPrice(new BigDecimal("100")).build();
        RoomTypeAvailabilityDTO free = RoomTypeAvailabilityDTO.builder().availableRooms(2).stayPrice(new BigDecimal("300")).build();

        assertEquals(new BigDecimal("300"), HotelAvailabilityDTO.builder().roomTypes(List.of(soldOut, free)).build().getStayPrice());
        assertNull(HotelAvailabilityDTO.builder().roomTypes(List.of(soldOut)).build().getStayPrice());
    }

    private Hotel hotel(Long id, String name, double price) {
        Room room = Room.builder()
                .roomType(RoomType.DOUBLE)
                .roomCount(1)
                .pricePerNight(price)
                .build();
        return Hotel.builder()
                .id(id)
                .name(name)
                .address(Address.builder().addressLine("Main").city("Istanbul").country("Turkey").build())
                .rooms(List.of(room))
                .build();
    }
}
