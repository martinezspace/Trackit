package com.trackit.bankaccountservice.dto;

import java.util.List;

//What saving a rule would do: how many transactions fit it, how many of them have its category already, how many would
//get it, and how many keep another one, because the user chose it themselves or an earlier rule did. The newest that fit.
public record RulePreviewResponseDTO(int fits, int already, int changes, int kept,
                                     List<TransactionResponseDTO> newest) {
}
