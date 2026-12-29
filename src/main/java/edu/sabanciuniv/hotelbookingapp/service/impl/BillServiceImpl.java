package edu.sabanciuniv.hotelbookingapp.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import edu.sabanciuniv.hotelbookingapp.domain.BillCalculator;
import edu.sabanciuniv.hotelbookingapp.exception.BillGenerationException;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.*;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.service.*;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BillServiceImpl implements BillService{

    private final BookingRepository bookingRepository;
    private final BookingService bookingService;
    private final HotelService hotelService;
    private final UserService userService;
    private final PaymentService paymentService;
    private final PricingService pricingService;
    private final BillCalculator billCalculator;

    @Override
    public BillDTO generateBill(Long bookingId, String userName, Boolean isManager) {
        Booking booking = findBooking(bookingId);

        if (!isAuthorized(booking, userName, isManager)) {
            throw new SecurityException("Access denied: Unauthorized User!");
        }
        return createBill(booking);
    }

    @Override
    public BillDTO generateBillForHotel(Long bookingId, Long hotelId) {
        Booking booking = findBooking(bookingId);
        if (!booking.getHotel().getId().equals(hotelId)) {
            throw new EntityNotFoundException("Booking ID " + bookingId + " is not at hotel ID " + hotelId);
        }
        return createBill(booking);
    }

    private Booking findBooking(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Booking not found with ID: " + bookingId));
    }

    private BillDTO createBill(Booking booking) {
        Long bookingId = booking.getId();
        // E3.1. Before findBookingById, which needs the payment
        PaymentDTO paymentDTO = paymentService.findPaymentByBookingId(bookingId)
                .orElseThrow(() -> new BillGenerationException(
                        "The bill could not be generated, because this booking has no payment record."));

        BookingDTO bookingDTO = bookingService.findBookingById(bookingId);
        HotelDTO hotelDTO = hotelService.mapHotelToHotelDto(booking.getHotel());
        UserDTO userDTO = userService.findUserDTOByUsername(bookingDTO.getCustomerEmail());
        List<NightPriceDTO> nightPricesDTO = pricingService.findNightPrices(bookingId);

        System.out.println("nightPrices size = " + (nightPricesDTO == null ? "null" : nightPricesDTO.size()));

        return billCalculator.calculateBill(bookingDTO, hotelDTO, userDTO, paymentDTO, nightPricesDTO);
    }

    private boolean isAuthorized(Booking booking, String userName, Boolean isManager){
        User allowedUser = Boolean.TRUE.equals(isManager)
                ? booking.getHotel().getHotelManager().getUser()
                : booking.getCustomer().getUser();
        return allowedUser.getUsername().equals(userName);
    }
}
