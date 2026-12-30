package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceRequestDTO {

    private Long id;
    private Long bookingId;
    private ServiceRequestType type;
    private String description;
    private ServiceRequestStatus status;
    private Long handledByStaffId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
