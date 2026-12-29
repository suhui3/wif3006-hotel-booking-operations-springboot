package edu.sabanciuniv.hotelbookingapp.event;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;

public record BookingCancelledEvent(BookingDTO bookingDTO){
    
}