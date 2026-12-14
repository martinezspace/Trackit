package com.trackit.investmentservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ImportIssueResponseDTO {
    //As shown in a spreadsheet, so the first row is 1
    private int rowNumber;
    private String kind;
    private String reason;
}
