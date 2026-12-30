package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.tables.FileMatchResponseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * What would be imported from a file, with its columns matched this way. Nothing is saved.
 *
 * @param count      how many transactions there would be, of which rows has the first
 * @param issueCount how many rows wouldn't be imported, of which issues has the first
 * @param onlyTrades whether purchases would count as money paid in, because the file has no deposits
 */
public record ImportPreviewResponseDTO(FileMatchResponseDTO file, int count, List<PreviewRowResponseDTO> rows,
                                       int issueCount, List<PreviewIssueResponseDTO> issues, boolean onlyTrades) {

    public record PreviewRowResponseDTO(
            int rowNumber,
            @Schema(implementation = TransactionType.class) String type,
            String date,
            @Nullable String instrument,
            @Nullable String quantity,
            @Nullable String price,
            @Nullable String priceCurrency,
            String amount,
            String currency,
            @Nullable String fee) {
    }

    public record PreviewIssueResponseDTO(int rowNumber, @Schema(implementation = IssueKind.class) String kind, String reason) {
    }
}
