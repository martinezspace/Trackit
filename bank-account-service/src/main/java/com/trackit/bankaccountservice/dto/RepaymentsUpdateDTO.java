package com.trackit.bankaccountservice.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

//Every payment that pays back a part of the expense. Ones left out count by themselves again.
public record RepaymentsUpdateDTO(@NotNull List<@NotNull UUID> transactionIds) {
}
