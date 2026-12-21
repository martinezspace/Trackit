package com.trackit.socialservice.dto.client;

import java.util.List;
import java.util.UUID;

//What social-service reads of bank-account-service's /api/categories. Mirrors CategoryResponseDTO by hand.
public record CategoryDTO(UUID id, String name, String code, List<CategoryDTO> children) {
}
