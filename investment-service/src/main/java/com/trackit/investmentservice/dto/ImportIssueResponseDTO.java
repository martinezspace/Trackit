package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.IssueKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ImportIssueResponseDTO {
    //As shown in a spreadsheet, so the first row is 1
    private int rowNumber;
    @Schema(implementation = IssueKind.class)
    private String kind;
    private String reason;
    //The share that doesn't match what the broker lists, when TrackIt knows it
    @Nullable private String instrumentId;
    @Nullable private String instrumentName;
}
