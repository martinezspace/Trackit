package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

//What the bank sent back in the address: a code when the user approved, an error when not
@Getter
@Setter
public class FinishConnectionDTO {
    @NotBlank
    private String state;
    @Nullable private String code;
    @Nullable private String error;
}
