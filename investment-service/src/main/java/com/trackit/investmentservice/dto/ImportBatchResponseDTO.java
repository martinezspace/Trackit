package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.ImportStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ImportBatchResponseDTO {

    private String id;
    private String accountId;
    @Schema(implementation = BrokerFormat.class)
    private String brokerFormat;
    private String filename;
    @Schema(implementation = ImportStatus.class)
    private String status;

    //Of an import that failed or is still running: the rows it saved, which undoing it takes out. Null otherwise.
    @Nullable private Integer savedSoFar;
    //Nullable until the import finishes
    @Nullable private Integer newCount;
    @Nullable private Integer duplicateCount;
    @Nullable private Integer skippedCount;
    @Nullable private Integer failedCount;
    //Rows of a kind TrackIt doesn't know, so the broker may have changed its file
    @Nullable private Integer unknownCount;
    //Shares held after the import that differ from what the broker's file lists. Null when nothing was checked.
    @Nullable private Integer mismatchCount;

    //Nullable - populated when the whole file fails
    @Nullable private String failureReason;

    //Nullable - populated when import finishes
    @Nullable private String finishedAt;
    private String createdAt;
}
