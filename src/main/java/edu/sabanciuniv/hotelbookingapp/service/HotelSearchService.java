package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelSearchCriteria;

import java.time.LocalDate;
import java.util.List;

public interface HotelSearchService {

    List<HotelAvailabilityDTO> findAvailableHotelsByCityAndDate(String city, LocalDate checkinDate, LocalDate checkoutDate);

    List<HotelAvailabilityDTO> findAvailableHotelsByCityAndDate(
            String city, LocalDate checkinDate, LocalDate checkoutDate, boolean recommended);

    List<HotelAvailabilityDTO> findAvailableHotelsByCityAndDate(
            String city, LocalDate checkinDate, LocalDate checkoutDate,
            boolean recommended, HotelSearchCriteria criteria);

    HotelAvailabilityDTO findAvailableHotelById(Long hotelId, LocalDate checkinDate, LocalDate checkoutDate);

    HotelAvailabilityDTO mapHotelToHotelAvailabilityDto(Hotel hotel, LocalDate checkinDate, LocalDate checkoutDate);
}
