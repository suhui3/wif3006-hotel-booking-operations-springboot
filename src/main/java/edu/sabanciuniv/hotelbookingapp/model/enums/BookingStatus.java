package edu.sabanciuniv.hotelbookingapp.model.enums;

public enum BookingStatus {

    CONFIRMED,
    CHECKED_IN,
    CHECKED_OUT,
    CANCELLED,
    NO_SHOW;

    public boolean holdsRooms() {
        return this != CANCELLED && this != NO_SHOW;
    }

    public boolean canChangeTo(BookingStatus next) {
        return switch (this) {
            case CONFIRMED -> next == CHECKED_IN || next == CANCELLED || next == NO_SHOW;
            case CHECKED_IN -> next == CHECKED_OUT;
            default -> false;
        };
    }

}
