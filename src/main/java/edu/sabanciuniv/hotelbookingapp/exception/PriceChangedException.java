package edu.sabanciuniv.hotelbookingapp.exception;

import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import lombok.Getter;

/**
 * Thrown when the price is no longer the one the customer saw. The customer has to confirm the new quote.
 */
@Getter
public class PriceChangedException extends RuntimeException {

    private final StayQuoteDTO newQuote;

    public PriceChangedException(StayQuoteDTO newQuote) {
        super("The price has changed to " + newQuote.getTotal());
        this.newQuote = newQuote;
    }

}
