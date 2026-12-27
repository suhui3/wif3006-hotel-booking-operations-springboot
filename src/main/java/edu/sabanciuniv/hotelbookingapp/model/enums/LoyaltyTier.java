package edu.sabanciuniv.hotelbookingapp.model.enums;

public enum LoyaltyTier {
    STANDARD("Standard"), SILVER("Silver"), GOLD("Gold");

    private final String label;

    LoyaltyTier(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
