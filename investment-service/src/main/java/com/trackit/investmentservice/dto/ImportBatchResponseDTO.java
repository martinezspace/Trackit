package com.trackit.investmentservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ImportBatchResponseDTO {

    private String id;
    private String accountId;
    private String brokerFormat;
    private String filename;
    private String status;

    //Nullable until the import finishes
    private Integer newCount;
    private Integer duplicateCount;
    private Integer skippedCount;
    private Integer failedCount;

    //Nullable - populated when the whole file fails
    private String failureReason;

    //Nullable - populated when import finishes
    private String finishedAt;
    private String createdAt;
}
