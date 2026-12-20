package com.trackit.socialservice.dto;

//What followers see: each switch on means shared
public record SharingResponseDTO(boolean savingsRate, boolean performance, boolean netWorthGrowth,
                                 boolean portfolioSplit, boolean portfolioInPosts, boolean amountSaved,
                                 boolean netWorth) {
}
