package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.model.TransactionDirection;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

//A rule the user is still writing. ruleId is the one being changed, null for a new one. Without a direction it's for
//money going either way.
public record RulePreviewRequestDTO(@Nullable UUID ruleId,
                                    @NotNull(message = "Match field is required") RuleMatchField matchField,
                                    @NotBlank(message = "Match pattern is required")
                                    @Size(max = 255, message = "Match pattern must be 255 characters or less")
                                    String matchPattern,
                                    @Nullable TransactionDirection direction,
                                    @NotNull(message = "Category ID is required") UUID categoryId) {
}
