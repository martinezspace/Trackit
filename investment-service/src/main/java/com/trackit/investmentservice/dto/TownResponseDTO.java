package com.trackit.investmentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class TownResponseDTO {

    private String id;
    private String name;
    //The municipality and voivodeship, because towns share names
    private String where;
}
