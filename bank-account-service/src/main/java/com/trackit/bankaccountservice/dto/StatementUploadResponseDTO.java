package com.trackit.bankaccountservice.dto;

import java.util.List;

/**
 * What came of a statement file: an import for each of its accounts, or the accounts it could belong to.
 * Then nothing was saved, and the file has to be sent again with the user's choice.
 */
public record StatementUploadResponseDTO(List<StatementImportResponseDTO> imports, List<AccountChoiceResponseDTO> whichAccount) {

    public record AccountChoiceResponseDTO(String id, String name) {
    }
}
