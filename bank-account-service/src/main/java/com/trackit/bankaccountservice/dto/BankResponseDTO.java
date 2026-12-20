package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BankResponseDTO {
    private String name;
    private String country;
    //Loaded by the browser from Enable Banking
    @Nullable private String logo;
}
