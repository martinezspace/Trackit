package com.trackit.socialservice.dto;

//Only the switches given change, the rest stay as they are
public record SharingUpdateDTO(Boolean savingsRate, Boolean performance, Boolean netWorthGrowth,
                               Boolean portfolioSplit, Boolean portfolioInPosts, Boolean amountSaved,
                               Boolean netWorth) {
}
