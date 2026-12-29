package edu.sabanciuniv.hotelbookingapp.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import edu.sabanciuniv.hotelbookingapp.domain.BillCalculator;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.*;
import edu.sabanciuniv.hotelbookingapp.service.*;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

/**
 * 
    //info
    private BookingDTO booking;
    private HotelDTO hotel;
    private UserDTO user;
    private PaymentDTO payment;
    private long nights;

    //price
    private List<NightPriceDTO> nightPrices;

    private BigDecimal subtotal; 
    private BigDecimal discountAmount;
    private BigDecimal totalPaid;
    private BigDecimal refundAmount;
    private BigDecimal netBalance;

    private LocalDateTime generatedAt;
    private boolean cancelledOrRefunded;
*/
@Service
@RequiredArgsConstructor
public class BillServiceImpl implements BillService{

    private final BookingService bookingService;
    private final HotelService hotelService;
    private final UserService userService;
    private final PaymentService paymentService;
    private final PricingService pricingService;
    private final BillCalculator billCalculator;
    private final CustomerService customerService;

    @Override
    public BillDTO generateBill(Long bookingId, String userName, Boolean isManager) {

        BookingDTO bookingDTO = bookingService.findBookingById(bookingId);

        
        Hotel hotel = hotelService.findHotelById(bookingDTO.getHotelId())
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found for booking: " + bookingDTO.getId()));
        HotelDTO hotelDTO = hotelService.mapHotelToHotelDto(hotel);

        UserDTO userDTO = userService.findUserDTOByUsername(bookingDTO.getCustomerEmail());

        boolean isAuthorized = isAuthorized(isManager, userName, hotelDTO, userDTO);

        if (!isAuthorized) {
            throw new SecurityException("Access denied: Unauthorized User!");
        }

        PaymentDTO paymentDTO = paymentService.findPaymentByBookingId(bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Payment not found for booking: " + bookingDTO.getId()));

        List<NightPriceDTO> nightPricesDTO = pricingService.findNightPrices(bookingDTO.getId());
        System.out.println("nightPrices size = " + (nightPricesDTO == null ? "null" : nightPricesDTO.size()));
        
        return billCalculator.calculateBill(bookingDTO, hotelDTO, userDTO, paymentDTO, nightPricesDTO);
    }

    private boolean isAuthorized(boolean isManager, String userName, HotelDTO hotelDTO, UserDTO userDTO){
        if(userName == null){
            return false;
        }
        if(Boolean.TRUE.equals(isManager)){
            return userName.equals(hotelDTO.getManagerUsername());
        }else{
            return userName.equals(userDTO.getUsername());
        }
    }
}

