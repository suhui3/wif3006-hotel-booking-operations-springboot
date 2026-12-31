package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceRequestSubmissionDTO {

    @NotNull(message = "Request type is required")
    private ServiceRequestType type;

    @NotBlank(message = "Request details cannot be empty")
    @Size(max = 2000, message = "Request details cannot exceed 2000 characters")
    private String description;
}
