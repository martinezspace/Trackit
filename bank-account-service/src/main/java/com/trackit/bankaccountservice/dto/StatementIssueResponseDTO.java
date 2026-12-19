package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.model.IssueKind;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StatementIssueResponseDTO {
    private int rowNumber;
    @Schema(implementation = IssueKind.class)
    private String kind;
    private String reason;
}
