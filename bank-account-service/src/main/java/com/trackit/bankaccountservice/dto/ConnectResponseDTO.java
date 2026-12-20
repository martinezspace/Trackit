package com.trackit.bankaccountservice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ConnectResponseDTO {
    private String connectionId;
    //Where to send the user, to log in at the bank and approve
    private String url;
}
