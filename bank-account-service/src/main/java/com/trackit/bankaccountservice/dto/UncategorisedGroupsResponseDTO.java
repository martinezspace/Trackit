package com.trackit.bankaccountservice.dto;

import java.util.List;

//What's left to sort, in groups that one choice sorts together, the largest first
public record UncategorisedGroupsResponseDTO(int transactionCount, List<UncategorisedGroupResponseDTO> groups) {
}
