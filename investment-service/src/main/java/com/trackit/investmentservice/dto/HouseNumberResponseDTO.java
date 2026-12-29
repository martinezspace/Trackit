package com.trackit.investmentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class HouseNumberResponseDTO {

    private String number;
    private PlaceDTO place;
}
