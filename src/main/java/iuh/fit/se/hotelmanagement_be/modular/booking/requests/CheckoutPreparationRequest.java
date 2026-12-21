package iuh.fit.se.hotelmanagement_be.modular.booking.requests;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CheckoutPreparationRequest {
    @NotEmpty
    List<String> bookingDetailIds;

    @Valid
    List<CheckoutSurchargeRequest> surcharges;
}
