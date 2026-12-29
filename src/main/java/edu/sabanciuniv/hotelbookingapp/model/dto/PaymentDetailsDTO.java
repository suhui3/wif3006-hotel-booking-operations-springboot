package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.FpxBank;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.model.enums.WalletProvider;
import edu.sabanciuniv.hotelbookingapp.validation.PaymentDetailsGroupProvider;
import edu.sabanciuniv.hotelbookingapp.validation.annotation.CardExpiry;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.validator.constraints.CreditCardNumber;
import org.hibernate.validator.group.GroupSequenceProvider;

/**
 * The payment form. Only the fields of the chosen method are validated. None of these details are saved.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@GroupSequenceProvider(PaymentDetailsGroupProvider.class)
public class PaymentDetailsDTO {

    @NotNull(message = "Choose a payment method")
    @Builder.Default
    private PaymentMethod paymentMethod = PaymentMethod.CREDIT_CARD;

    @NotBlank(message = "Cardholder name cannot be empty", groups = Card.class)
    @Pattern(regexp = "^[a-zA-Z\\s]*$", message = "Cardholder name must contain only letters and spaces", groups = Card.class)
    @Size(min = 3, max = 50, message = "Cardholder name should be between 3 and 50 characters", groups = Card.class)
    private String cardholderName;

    // 16 digits + Luhn check
    @NotNull(message = "Invalid credit card number", groups = Card.class)
    @CreditCardNumber(message = "Invalid credit card number", groups = Card.class)
    @ToString.Exclude
    private String cardNumber;

    @CardExpiry(groups = Card.class)
    private String expirationDate;

    @NotNull(message = "CVC must be 3 digits", groups = Card.class)
    @Pattern(regexp = "^\\d{3}$", message = "CVC must be 3 digits", groups = Card.class)
    @ToString.Exclude
    private String cvc;

    @NotNull(message = "Choose your bank", groups = Fpx.class)
    private FpxBank fpxBank;

    @NotNull(message = "Choose your e-wallet", groups = EWallet.class)
    private WalletProvider walletProvider;

    @NotNull(message = "Enter a phone number such as 0123456789", groups = EWallet.class)
    @Pattern(regexp = "^01\\d{8,9}$", message = "Enter a phone number such as 0123456789", groups = EWallet.class)
    private String walletPhone;

    // Validation groups, one per payment method
    public interface Card {
    }

    public interface Fpx {
    }

    public interface EWallet {
    }

}
