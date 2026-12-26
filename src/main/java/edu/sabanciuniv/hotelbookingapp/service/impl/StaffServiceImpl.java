package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.repository.StaffRepository;
import edu.sabanciuniv.hotelbookingapp.service.StaffService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StaffServiceImpl implements StaffService {

    private final StaffRepository staffRepository;

    @Override
    public Long findHotelIdByUserId(Long userId) {
        return staffRepository.findHotelIdByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("No hotel is assigned to user ID " + userId));
    }

}
