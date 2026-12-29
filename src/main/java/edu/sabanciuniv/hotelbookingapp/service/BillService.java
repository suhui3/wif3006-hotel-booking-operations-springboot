package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.BillDTO;

public interface BillService {
    BillDTO generateBill(Long bookingId, String userName, Boolean isManager);
}
