package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

//Who they're with (null when there's nothing to go by), how many, and the newest few, newest first
public record UncategorisedGroupResponseDTO(@Nullable String payee, int count, List<TransactionResponseDTO> latest) {
}
