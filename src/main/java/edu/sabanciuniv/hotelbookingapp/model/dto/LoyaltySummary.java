package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTier;

public record LoyaltySummary(long balance, long lifetimePoints, LoyaltyTier tier) {
}
