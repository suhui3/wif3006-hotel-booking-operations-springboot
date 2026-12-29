package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.BillDTO;

public interface BillService {
    BillDTO generateBill(Long bookingId, String userName, Boolean isManager);

    /**
     * The bill for the front desk of this hotel (UC-18).
     *
     * @throws jakarta.persistence.EntityNotFoundException if the booking is not at this hotel
     */
    BillDTO generateBillForHotel(Long bookingId, Long hotelId);
}
