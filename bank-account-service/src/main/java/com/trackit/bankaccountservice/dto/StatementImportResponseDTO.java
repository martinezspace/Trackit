package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.model.ImportStatus;
import com.trackit.bankaccountservice.model.StatementFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StatementImportResponseDTO {
    private String id;
    //Empty when the file couldn't be read far enough to know its account
    @Nullable private String accountId;
    @Nullable private String accountName;
    //Empty when TrackIt doesn't recognise the file
    @Schema(implementation = StatementFormat.class)
    @Nullable private String format;
    private String filename;
    @Schema(implementation = ImportStatus.class)
    private String status;
    @Nullable private Integer newCount;
    @Nullable private Integer duplicateCount;
    @Nullable private Integer failedCount;
    //Rows whose balance doesn't follow from the others. Null when the balances couldn't be checked.
    @Nullable private Integer mismatchCount;
    //Payments that weren't settled yet, so they were left out
    @Nullable private Integer pendingCount;
    @Nullable private String failureReason;
    private String createdAt;
}
