package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.BookingStatusRules;
import edu.sabanciuniv.hotelbookingapp.domain.RefundCalculator;
import edu.sabanciuniv.hotelbookingapp.domain.RefundPolicy;
import edu.sabanciuniv.hotelbookingapp.event.BookingCancelledEvent;
import edu.sabanciuniv.hotelbookingapp.exception.PriceChangedException;
import edu.sabanciuniv.hotelbookingapp.model.*;
import edu.sabanciuniv.hotelbookingapp.model.dto.AddressDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.CancellationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.service.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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
    private final StaffService staffService;
    private final ApplicationEventPublisher eventPublisher;
    private final RefundCalculator refundCalculator;
    private final BookingStatusRules statusRules = new BookingStatusRules();
    private final RefundPolicy refundPolicy = new RefundPolicy();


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
    public BookingDTO confirmBooking(BookingInitiationDTO bookingInitiationDTO, Long userId, long points,
                                     PaymentDetailsDTO paymentDetails) {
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
        // If this is declined, the exception also undoes the booking
        PaymentResult payment = paymentService.charge(paymentDetails, quote.getTotal(), discount);
        savedBooking.setPayment(paymentService.savePayment(savedBooking, quote.getTotal(), discount, payment));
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
                .refundAmount(booking.getPayment().getRefundAmount())
                .hotelName(booking.getHotel().getName())
                .hotelAddress(addressDto)
                .customerName(customerUser.getName() + " " + customerUser.getLastName())
                .customerEmail(customerUser.getUsername())
                .paymentStatus(booking.getPayment().getPaymentStatus())
                .paymentMethod(booking.getPayment().getPaymentMethod())
                .status(booking.getStatus())
                .checkedInAt(booking.getCheckedInAt())
                .checkedOutAt(booking.getCheckedOutAt())
                .cancelledAt(booking.getCancelledAt())
                .statusChangedAt(booking.getStatusChangedAt())
                .lastStatusTrigger(booking.getLastStatusTrigger())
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
    public BookingDTO changeStatus(Long bookingId, BookingStatus newStatus, Long actorUserId) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Select a booking status");
        }
        Booking booking = findBooking(bookingId);
        BookingStatusTrigger trigger = findTrigger(booking, actorUserId);
        //if (newStatus == BookingStatus.CANCELLED) {
        //    return cancel(booking, trigger);
        //}
        return mapBookingModelToBookingDto(applyStatus(booking, newStatus, trigger));
    }

    @Override
    @Transactional(readOnly = true)
    public CancellationDTO previewCancellation(Long bookingId, Long actorUserId) {
        Booking booking = findBooking(bookingId);
        BookingStatusTrigger trigger = findTrigger(booking, actorUserId);
        requireAllowed(booking, BookingStatus.CANCELLED, trigger);

        BookingDTO bookingDTO = mapBookingModelToBookingDto(booking);
        BigDecimal previewRefund = BigDecimal.ZERO;
        Optional<PaymentDTO> paymentOpt = paymentService.findPaymentByBookingId(booking.getId());
        if (paymentOpt.isPresent() && paymentOpt.get().getPaymentStatus() == PaymentStatus.COMPLETED) {
            previewRefund = refundCalculator.calculateRefundAmount(bookingDTO, paymentOpt.get());
        }

        return new CancellationDTO(
                bookingDTO,
                previewRefund,
                refundPolicy.lastFreeDay(booking.getCheckinDate())
        );
    }

    /** 
    @Override
    @Transactional
    public BookingDTO cancelBooking(Long bookingId, Long actorUserId, BigDecimal expectedRefund) {
        Booking booking = findBooking(bookingId);
        BookingStatusTrigger trigger = findTrigger(booking, actorUserId);
        requireAllowed(booking, BookingStatus.CANCELLED, trigger);
        if (findRefund(booking, trigger).compareTo(expectedRefund) != 0) {
            throw new IllegalStateException("The refund has changed since you opened the page. Check it and confirm again.");
        }
        return cancel(booking, trigger);
    }

    private BookingDTO cancel(Booking booking, BookingStatusTrigger trigger) {
        BigDecimal refund = findRefund(booking, trigger);
        applyStatus(booking, BookingStatus.CANCELLED, trigger);
        if (refund.signum() > 0) {
            paymentService.refund(booking.getPayment(), refund);
            loyaltyService.returnPoints(booking.getId());
        }
        return mapBookingModelToBookingDto(booking);
    }

    private BigDecimal findRefund(Booking booking, BookingStatusTrigger trigger) {
        return refundPolicy.refundFor(booking.getPayment().getTotalPrice(), trigger, booking.getCheckinDate(), LocalDate.now());
    }*/

    @Override
    @Transactional
    public void markNoShow(Long bookingId, Long managerUserId) {
        Booking booking = findBooking(bookingId);
        applyStatus(booking, BookingStatus.NO_SHOW,
                managerUserId == null ? BookingStatusTrigger.SCHEDULER : findTrigger(booking, managerUserId));
    }

    @Override
    public List<BookingStatus> getAllowedNextStatusesForManager(BookingDTO booking) {
        return statusRules.allowedNextStatuses(booking.getStatus(), BookingStatusTrigger.MANAGER,
                booking.getCheckinDate(), booking.getCheckoutDate(), LocalDate.now());
    }

    private Booking findBooking(Long bookingId) {
        return bookingRepository.findById(bookingId).orElseThrow(() -> bookingNotFound(bookingId));
    }

    private EntityNotFoundException bookingNotFound(Long bookingId) {
        return new EntityNotFoundException("Booking not found with ID: " + bookingId);
    }

    // The only place that changes the status of a saved booking
    private Booking applyStatus(Booking booking, BookingStatus newStatus, BookingStatusTrigger trigger) {
        requireAllowed(booking, newStatus, trigger);

        LocalDateTime now = LocalDateTime.now();
        booking.setStatus(newStatus);
        switch (newStatus) {
            case CHECKED_IN -> booking.setCheckedInAt(now);
            case CHECKED_OUT -> booking.setCheckedOutAt(now);
            case CANCELLED -> booking.setCancelledAt(now);
            default -> {}
        }
        booking.setLastStatusTrigger(trigger);
        booking.setStatusChangedAt(now);
        // Flush now, so that a change made by someone else is found here and not after the caller has continued
        Booking savedBooking = bookingRepository.saveAndFlush(booking);
        BookingDTO bookingDTO = mapBookingModelToBookingDto(savedBooking);

        if(newStatus == BookingStatus.CANCELLED){
            eventPublisher.publishEvent(new BookingCancelledEvent(bookingDTO));
        }
        
        return booking;
    }

    private void requireAllowed(Booking booking, BookingStatus newStatus, BookingStatusTrigger trigger) {
        statusRules.checkChange(booking.getStatus(), newStatus, trigger,
                booking.getCheckinDate(), booking.getCheckoutDate(), LocalDate.now());
    }

    // A user without a link to the booking gets the same error as for a booking that does not exist
    private BookingStatusTrigger findTrigger(Booking booking, Long actorUserId) {
        if (booking.getCustomer().getUser().getId().equals(actorUserId)) {
            return BookingStatusTrigger.CUSTOMER;
        }
        if (booking.getHotel().getHotelManager().getUser().getId().equals(actorUserId)) {
            return BookingStatusTrigger.MANAGER;
        }
        if (worksAtHotel(actorUserId, booking.getHotel().getId())) {
            return BookingStatusTrigger.STAFF;
        }
        throw bookingNotFound(booking.getId());
    }

    private boolean worksAtHotel(Long userId, Long hotelId) {
        try {
            return staffService.findHotelIdByUserId(userId).equals(hotelId);
        } catch (EntityNotFoundException e) {
            return false;
        }
    }

    @Override
    public List<BookingDTO> findByHotelAndStatus(Long hotelId, BookingStatus status) {
        return bookingRepository.findByHotelIdAndStatus(hotelId, status).stream()
                .map(this::mapBookingModelToBookingDto)
                .collect(Collectors.toList());
    }
}
