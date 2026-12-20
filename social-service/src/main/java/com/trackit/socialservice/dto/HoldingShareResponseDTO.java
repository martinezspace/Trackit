package com.trackit.socialservice.dto;

//One holding as a share of all of them, from 0 to 1, rounded to a tenth of a percent. Never its amount.
public record HoldingShareResponseDTO(String instrumentId, String name, String share) {
}
