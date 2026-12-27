package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;

//The expense that money received pays back a part of
public record RepaidExpenseResponseDTO(String id, @Nullable String title, String bookingDate) {
}
