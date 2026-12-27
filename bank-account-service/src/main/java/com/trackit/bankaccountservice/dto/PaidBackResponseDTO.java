package com.trackit.bankaccountservice.dto;

//What others paid back of an expense, in one currency
public record PaidBackResponseDTO(String currency, String amount) {
}
