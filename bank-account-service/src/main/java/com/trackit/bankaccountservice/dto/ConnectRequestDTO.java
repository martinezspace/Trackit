package com.trackit.bankaccountservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConnectRequestDTO {
    @NotBlank
    private String bankName;
    @Pattern(regexp = "[A-Z]{2}")
    private String country = "PL";
}
