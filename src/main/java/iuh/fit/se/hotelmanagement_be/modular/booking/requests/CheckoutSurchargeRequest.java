package iuh.fit.se.hotelmanagement_be.modular.booking.requests;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CheckoutSurchargeRequest {
    @NotBlank
    String bookingDetailId;

    @NotNull
    @DecimalMin("0.0")
    BigDecimal amount;

    @Size(max = 500)
    String reason;
}
