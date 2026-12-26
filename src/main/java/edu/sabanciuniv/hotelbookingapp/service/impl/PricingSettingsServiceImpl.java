package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.PricingSettingsValidator;
import edu.sabanciuniv.hotelbookingapp.exception.InvalidPricingException;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.PeakSeason;
import edu.sabanciuniv.hotelbookingapp.model.PricingPolicy;
import edu.sabanciuniv.hotelbookingapp.model.dto.PeakSeasonDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PeakSeasonRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PricingPolicyRepository;
import edu.sabanciuniv.hotelbookingapp.service.PricingSettingsService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PricingSettingsServiceImpl implements PricingSettingsService {

    private final HotelRepository hotelRepository;
    private final PricingPolicyRepository pricingPolicyRepository;
    private final PeakSeasonRepository peakSeasonRepository;

    private final PricingSettingsValidator pricingSettingsValidator = new PricingSettingsValidator();

    @Override
    @Transactional
    public PricingSettingsDTO findSettings(Long hotelId) {
        PricingSettingsDTO settings = new PricingSettingsDTO();
        pricingPolicyRepository.findByHotel_Id(hotelId).ifPresent(policy -> {
            settings.setWeekendSurchargePercent(policy.getWeekendSurchargePercent());
            settings.setLongStayMinNights(policy.getLongStayMinNights());
            settings.setLongStayDiscountPercent(policy.getLongStayDiscountPercent());
        });
        settings.setPeakSeasons(new ArrayList<>(peakSeasonRepository.findByHotel_IdOrderByStartDate(hotelId).stream()
                .map(this::mapPeakSeasonToDto)
                .toList()));
        return settings;
    }

    @Override
    @Transactional
    public void saveSettings(Long hotelId, Long managerId, PricingSettingsDTO settings) {
        // The lock makes a second save wait, so that two saves cannot leave overlapping seasons
        Hotel hotel = hotelRepository.findByIdForUpdate(hotelId)
                .filter(found -> found.getHotelManager().getId().equals(managerId))
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found"));

        Map<String, String> errors = pricingSettingsValidator.validate(settings);
        if (!errors.isEmpty()) {
            throw new InvalidPricingException(errors);
        }

        PricingPolicy policy = pricingPolicyRepository.findByHotel_Id(hotelId)
                .orElseGet(() -> PricingPolicy.builder().hotel(hotel).build());
        policy.setWeekendSurchargePercent(settings.getWeekendSurchargePercent());
        policy.setLongStayDiscountPercent(settings.getLongStayDiscountPercent());
        pricingPolicyRepository.save(policy);

        peakSeasonRepository.deleteAllInBatch(peakSeasonRepository.findByHotel_IdOrderByStartDate(hotelId));
        List<PeakSeason> seasons = settings.getPeakSeasons().stream()
                .map(season -> mapDtoToPeakSeason(season, hotel))
                .toList();
        peakSeasonRepository.saveAll(seasons);
        log.info("Saved the pricing rules of hotel ID {}: {}, {}", hotelId, policy, seasons);
    }

    private PeakSeasonDTO mapPeakSeasonToDto(PeakSeason season) {
        return PeakSeasonDTO.builder()
                .name(season.getName())
                .startDate(season.getStartDate())
                .endDate(season.getEndDate())
                .increasePercent(season.getIncreasePercent())
                .build();
    }

    private PeakSeason mapDtoToPeakSeason(PeakSeasonDTO season, Hotel hotel) {
        return PeakSeason.builder()
                .hotel(hotel)
                .name(season.getName().strip())
                .startDate(season.getStartDate())
                .endDate(season.getEndDate())
                .increasePercent(season.getIncreasePercent())
                .build();
    }

}
