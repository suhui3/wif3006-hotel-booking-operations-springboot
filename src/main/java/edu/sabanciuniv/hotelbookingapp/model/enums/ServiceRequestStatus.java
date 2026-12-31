package edu.sabanciuniv.hotelbookingapp.model.enums;

public enum ServiceRequestStatus {
    PENDING,
    IN_PROGRESS,
    RESOLVED;

    public boolean canChangeTo(ServiceRequestStatus next) {
        return switch (this) {
            case PENDING -> next == IN_PROGRESS;
            case IN_PROGRESS -> next == RESOLVED;
            case RESOLVED -> false;
        };
    }
}
