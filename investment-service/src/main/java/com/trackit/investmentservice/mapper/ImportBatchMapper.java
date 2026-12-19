package com.trackit.investmentservice.mapper;

import com.trackit.investmentservice.dto.ImportBatchResponseDTO;
import com.trackit.investmentservice.dto.ImportIssueResponseDTO;
import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportIssue;
import org.springframework.stereotype.Component;

@Component
public class ImportBatchMapper {

    //Entity -> ResponseDTO
    public ImportBatchResponseDTO toResponseDTO(ImportBatch batch) {
        ImportBatchResponseDTO response = new ImportBatchResponseDTO();
        response.setId(batch.getId().toString());
        response.setAccountId(batch.getAccount().getId().toString());
        response.setBrokerFormat(batch.getBrokerFormat().name());
        response.setFilename(batch.getFilename());
        response.setStatus(batch.getStatus().name());
        response.setNewCount(batch.getNewCount());
        response.setDuplicateCount(batch.getDuplicateCount());
        response.setSkippedCount(batch.getSkippedCount());
        response.setFailedCount(batch.getFailedCount());
        response.setUnknownCount(batch.getUnknownCount());
        response.setMismatchCount(batch.getMismatchCount());
        response.setFailureReason(batch.getFailureReason());
        response.setFinishedAt(batch.getFinishedAt() != null
                ? batch.getFinishedAt().toString()
                : null);
        response.setCreatedAt(batch.getCreatedAt() != null
                ? batch.getCreatedAt().toString()
                : null);
        return response;
    }
    //toEntity doesn't exists, logic will belong in the service

    public ImportIssueResponseDTO toIssueDTO(ImportIssue issue) {
        ImportIssueResponseDTO response = new ImportIssueResponseDTO();
        response.setRowNumber(issue.getRowNumber());
        response.setKind(issue.getKind().name());
        response.setReason(issue.getReason());
        if (issue.getInstrument() != null) {
            response.setInstrumentId(issue.getInstrument().getId().toString());
            response.setInstrumentName(issue.getInstrument().getName());
        }
        return response;
    }
}
