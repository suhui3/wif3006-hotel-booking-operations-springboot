package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDTO;

public interface SimulatedRefundService {
    PaymentDTO refund(BookingDTO bookintDTO);
}
