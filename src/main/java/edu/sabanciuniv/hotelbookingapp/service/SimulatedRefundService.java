package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;

public interface SimulatedRefundService {
    PaymentDTO refund(BookingDTO bookintDTO, BookingStatusTrigger cancelledBy);
}
