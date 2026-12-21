package com.trackit.socialservice.dto;

import java.util.List;

//What the user lets their partner see. An account that isn't listed isn't shared.
public record HouseholdSharingDTO(boolean followerView, List<HouseholdAccountDTO> accounts) {

    public static final HouseholdSharingDTO NOTHING = new HouseholdSharingDTO(false, List.of());
}
