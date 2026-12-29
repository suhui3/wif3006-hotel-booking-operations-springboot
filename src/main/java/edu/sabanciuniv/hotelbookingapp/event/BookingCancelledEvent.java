package edu.sabanciuniv.hotelbookingapp.event;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;

public record BookingCancelledEvent(BookingDTO bookingDTO, BookingStatusTrigger cancelledBy){
    
}