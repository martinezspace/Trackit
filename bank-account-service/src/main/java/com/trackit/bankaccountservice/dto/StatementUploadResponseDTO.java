package com.trackit.bankaccountservice.dto;

import java.util.List;

/**
 * What came of a statement file: an import for each of its accounts, or the accounts it could belong to.
 * Then nothing was saved, and the file has to be sent again with the user's choice.
 *
 * @param unknownBank whether nothing was saved because TrackIt doesn't know the file, so its columns have to be matched
 */
public record StatementUploadResponseDTO(List<StatementImportResponseDTO> imports, List<AccountChoiceResponseDTO> whichAccount,
                                         boolean unknownBank) {

    public record AccountChoiceResponseDTO(String id, String name) {
    }
}
