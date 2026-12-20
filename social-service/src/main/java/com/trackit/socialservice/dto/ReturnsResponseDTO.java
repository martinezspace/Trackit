package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

/**
 * How someone's investments did, in percent only, so that the viewer sees the kind of return they chose in Settings.
 * The same fields as investment-service's performance, without its amounts.
 */
public record ReturnsResponseDTO(@Nullable String returnPct, @Nullable String priceReturnPct,
                                 @Nullable String putInReturnPct, @Nullable String pricePutInReturnPct,
                                 @Nullable Long investedDays) {

    //Not shared, or not known
    public static final ReturnsResponseDTO NONE = new ReturnsResponseDTO(null, null, null, null, null);
}
