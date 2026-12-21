package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//An investment account the user shares, with the name followers see it by, if they gave one
public record SharedAccountResponseDTO(String accountId, @Nullable String publicName) {
}
