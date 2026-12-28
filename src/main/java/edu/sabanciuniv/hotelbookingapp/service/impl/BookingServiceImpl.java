package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.exception.PriceChangedException;
import edu.sabanciuniv.hotelbookingapp.model.*;
import edu.sabanciuniv.hotelbookingapp.model.dto.AddressDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.service.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final AvailabilityService availabilityService;
    private final PricingService pricingService;
    private final PaymentService paymentService;
    private final CustomerService customerService;
    private final HotelService hotelService;
    private final LoyaltyService loyaltyService;


    @Override
    @Transactional
    public Booking saveBooking(BookingInitiationDTO bookingInitiationDTO, Long userId) {
        validateBookingDates(bookingInitiationDTO.getCheckinDate(), bookingInitiationDTO.getCheckoutDate());

        Customer customer = customerService.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found with user ID: " + userId));

        Hotel hotel = hotelService.findHotelById(bookingInitiationDTO.getHotelId())
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found with ID: " + bookingInitiationDTO.getHotelId()));

        Booking booking = mapBookingInitDtoToBookingModel(bookingInitiationDTO, customer, hotel);

        return bookingRepository.save(booking);
    }

    @Override
    @Transactional
    public BookingDTO confirmBooking(BookingInitiationDTO bookingInitiationDTO, Long userId) {
        return confirmBooking(bookingInitiationDTO, userId, 0);
    }

    @Override
    @Transactional
    public BookingDTO confirmBooking(BookingInitiationDTO bookingInitiationDTO, Long userId, long points) {
        // Must be the first query of the transaction, and before the booking is saved (see AvailabilityService)
        availabilityService.requireAvailable(bookingInitiationDTO.getHotelId(), bookingInitiationDTO.getCheckinDate(),
                bookingInitiationDTO.getCheckoutDate(), bookingInitiationDTO.getRoomSelections());

        StayQuoteDTO quote = pricingService.quote(bookingInitiationDTO.getHotelId(), bookingInitiationDTO.getCheckinDate(),
                bookingInitiationDTO.getCheckoutDate(), bookingInitiationDTO.getRoomSelections());
        if (quote.getLines().isEmpty()) {
            throw new IllegalArgumentException("Select at least one room");
        }
        BigDecimal totalSeenByCustomer = bookingInitiationDTO.getTotalPrice();
        if (totalSeenByCustomer == null || quote.getTotal().compareTo(totalSeenByCustomer) != 0) {
            throw new PriceChangedException(quote);
        }

        Booking savedBooking = this.saveBooking(bookingInitiationDTO, userId);
        Long customerId = savedBooking.getCustomer().getId();
        BigDecimal discount = points == 0 ? BigDecimal.ZERO
                : loyaltyService.previewDiscount(customerId, points, quote.getTotal());
        Payment savedPayment = paymentService.savePayment(bookingInitiationDTO, savedBooking, discount);
        if (savedPayment.getPaymentStatus() != PaymentStatus.COMPLETED) {
            throw new IllegalStateException("The simulated payment was declined.");
        }
        savedBooking.setPayment(savedPayment);
        bookingRepository.save(savedBooking);
        pricingService.saveNightPrices(savedBooking.getId(), quote);
        if (points != 0) {
            loyaltyService.redeem(customerId, savedBooking.getId(), points, quote.getTotal());
        }
        return mapBookingModelToBookingDto(savedBooking);
    }

    @Override
    public List<BookingDTO> findAllBookings() {
        List<Booking> bookings = bookingRepository.findAll();
        return bookings.stream()
                .map(this::mapBookingModelToBookingDto)
                .collect(Collectors.toList());
    }

    @Override
    public BookingDTO findBookingById(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Booking not found with ID: " + bookingId));
        return mapBookingModelToBookingDto(booking);
    }

    @Override
    public List<BookingDTO> findBookingsByCustomerId(Long customerId) {
        List<Booking> bookingDTOs = bookingRepository.findBookingsByCustomerId(customerId);
        return bookingDTOs.stream()
                .map(this::mapBookingModelToBookingDto)
                .sorted(Comparator.comparing(BookingDTO::getCheckinDate))
                .collect(Collectors.toList());
    }

    @Override
    public BookingDTO findBookingByIdAndCustomerId(Long bookingId, Long customerId) {
        Booking booking = bookingRepository.findBookingByIdAndCustomerId(bookingId, customerId)
                .orElseThrow(() -> new EntityNotFoundException("Booking not found with ID: " + bookingId));
        return mapBookingModelToBookingDto(booking);
    }

    @Override
    public List<BookingDTO> findBookingsByManagerId(Long managerId) {
        List<Hotel> hotels = hotelService.findAllHotelsByManagerId(managerId);
        return hotels.stream()
                .flatMap(hotel -> bookingRepository.findBookingsByHotelId(hotel.getId()).stream())
                .map(this::mapBookingModelToBookingDto)
                .collect(Collectors.toList());
    }

    @Override
    public BookingDTO findBookingByIdAndManagerId(Long bookingId, Long managerId) {
        Booking booking = bookingRepository.findBookingByIdAndHotel_HotelManagerId(bookingId, managerId)
                .orElseThrow(() -> new EntityNotFoundException("Booking not found with ID: " + bookingId + " and manager ID: " + managerId));
        return mapBookingModelToBookingDto(booking);
    }

    private void validateBookingDates(LocalDate checkinDate, LocalDate checkoutDate) {
        if (checkinDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past");
        }
        if (checkoutDate.isBefore(checkinDate.plusDays(1))) {
            throw new IllegalArgumentException("Check-out date must be after check-in date");
        }
    }

    @Override
    public BookingDTO mapBookingModelToBookingDto(Booking booking) {
        AddressDTO addressDto = AddressDTO.builder()
                .addressLine(booking.getHotel().getAddress().getAddressLine())
                .city(booking.getHotel().getAddress().getCity())
                .country(booking.getHotel().getAddress().getCountry())
                .build();

        List<RoomSelectionDTO> roomSelections = booking.getBookedRooms().stream()
                .map(room -> RoomSelectionDTO.builder()
                        .roomType(room.getRoomType())
                        .count(room.getCount())
                        .build())
                .collect(Collectors.toList());

        User customerUser = booking.getCustomer().getUser();

        return BookingDTO.builder()
                .id(booking.getId())
                .confirmationNumber(booking.getConfirmationNumber())
                .bookingDate(booking.getBookingDate())
                .customerId(booking.getCustomer().getId())
                .hotelId(booking.getHotel().getId())
                .checkinDate(booking.getCheckinDate())
                .checkoutDate(booking.getCheckoutDate())
                .roomSelections(roomSelections)
                .totalPrice(booking.getPayment().getTotalPrice())
                .discountAmount(booking.getPayment().getDiscountAmount())
                .hotelName(booking.getHotel().getName())
                .hotelAddress(addressDto)
                .customerName(customerUser.getName() + " " + customerUser.getLastName())
                .customerEmail(customerUser.getUsername())
                .paymentStatus(booking.getPayment().getPaymentStatus())
                .paymentMethod(booking.getPayment().getPaymentMethod())
                .status(booking.getStatus())
                .build();
    }

    private Booking mapBookingInitDtoToBookingModel(BookingInitiationDTO bookingInitiationDTO, Customer customer, Hotel hotel) {
        Booking booking = Booking.builder()
                .customer(customer)
                .hotel(hotel)
                .checkinDate(bookingInitiationDTO.getCheckinDate())
                .checkoutDate(bookingInitiationDTO.getCheckoutDate())
                .build();

        for (RoomSelectionDTO roomSelection : bookingInitiationDTO.getRoomSelections()) {
            if (roomSelection.getCount() > 0) {
                BookedRoom bookedRoom = BookedRoom.builder()
                        .booking(booking)
                        .roomType(roomSelection.getRoomType())
                        .count(roomSelection.getCount())
                        .build();
                booking.getBookedRooms().add(bookedRoom);
            }
        }

        return booking;
    }

    @Override
    @Transactional
    public BookingDTO changeStatus(Long bookingId, Long managerId, BookingStatus newStatus) {
        if (newStatus == null){
            throw new IllegalArgumentException("New booking status cannot be null");
        }
        Booking booking = bookingRepository.findBookingByIdAndHotel_HotelManagerId(bookingId, managerId)
        .orElseThrow(()->new EntityNotFoundException("Booking not found with ID: "+bookingId+" for manager ID: "+managerId));

        BookingStatus currentStatus = booking.getStatus();
        if(!currentStatus.canChangeTo(newStatus)){
            throw new IllegalStateException();
        }

        LocalDateTime now = LocalDateTime.now();

        booking.setStatus(newStatus);
        switch (newStatus) {
            case CHECKED_IN -> booking.setCheckedInAt(now);
            case CHECKED_OUT -> booking.setCheckedOutAt(now);
            case CANCELLED -> booking.setCancelledAt(now);
            default -> {}
        }
        booking.setLastStatusTrigger(BookingStatusTrigger.MANAGER);
        booking.setStatusChangedAt(now);

        Booking updatedBooking = bookingRepository.save(booking);

        return mapBookingModelToBookingDto(updatedBooking);
    }

    private List<BookingStatus> getAllowedNextStatuses(BookingStatus currentStatus) {
        if(currentStatus == null){
            return List.of();
        }
        return Arrays.stream(BookingStatus.values()).filter(currentStatus::canChangeTo).toList();
    }

    @Override
    public List<BookingStatus> getAllowedNextStatusesForManager(BookingStatus currentStatus) {
        return getAllowedNextStatuses(currentStatus).stream()
            .filter(s -> s == BookingStatus.NO_SHOW || s == BookingStatus.CANCELLED)
            .toList();
    }


    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Override
    public boolean markNoShowByScheduler(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        // skip if booking not found
        if(booking == null){
            return false;
        }
        // skip if booking status is not confirm or cannot change to noShow
        BookingStatus currentStatus = booking.getStatus();
        if(currentStatus != BookingStatus.CONFIRMED
            || !currentStatus.canChangeTo(BookingStatus.NO_SHOW)
        ){
            return false;
        }

        //update to no_show
        booking.setStatus(BookingStatus.NO_SHOW);
        booking.setLastStatusTrigger(BookingStatusTrigger.SCHEDULER);
        booking.setStatusChangedAt(LocalDateTime.now());
        bookingRepository.save(booking);
        return true;
    }

    @Override
    public List<BookingDTO> findByHotelAndStatus(Long hotelId, BookingStatus status) {
        return bookingRepository.findByHotelIdAndStatus(hotelId, status).stream()
                .map(this::mapBookingModelToBookingDto)
                .collect(Collectors.toList());
    }
}
