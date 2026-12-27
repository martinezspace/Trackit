package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.model.OtherAccountAnswer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record OtherAccountAnswerDTO(@NotBlank String number, @NotNull OtherAccountAnswer answer) {
}
