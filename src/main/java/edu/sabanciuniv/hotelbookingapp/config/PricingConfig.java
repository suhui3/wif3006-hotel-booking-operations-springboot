package edu.sabanciuniv.hotelbookingapp.config;

import edu.sabanciuniv.hotelbookingapp.domain.LongStayRule;
import edu.sabanciuniv.hotelbookingapp.domain.PeakSeasonRule;
import edu.sabanciuniv.hotelbookingapp.domain.PricingCalculator;
import edu.sabanciuniv.hotelbookingapp.domain.PricingRule;
import edu.sabanciuniv.hotelbookingapp.domain.WeekendRule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the pricing rules. Spring injects every PricingRule bean into the calculator, so a new rule only
 * needs a new bean here. The classes themselves have no Spring annotations.
 */
@Configuration
public class PricingConfig {

    @Bean
    public PricingRule peakSeasonRule() {
        return new PeakSeasonRule();
    }

    @Bean
    public PricingRule weekendRule() {
        return new WeekendRule();
    }

    @Bean
    public PricingRule longStayRule() {
        return new LongStayRule();
    }

    @Bean
    public PricingCalculator pricingCalculator(List<PricingRule> pricingRules) {
        return new PricingCalculator(pricingRules);
    }

}
