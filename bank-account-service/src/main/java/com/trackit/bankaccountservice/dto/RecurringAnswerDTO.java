package com.trackit.bankaccountservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RecurringAnswerDTO(@NotBlank @Size(max = 255) String payee,
                                 @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
                                 @NotNull Boolean recurring) {
}
