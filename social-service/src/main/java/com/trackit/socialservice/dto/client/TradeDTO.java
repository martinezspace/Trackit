package com.trackit.socialservice.dto.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What social-service reads of investment-service's /api/portfolio/trades. Mirrors TradeResponseDTO by hand, so change
 * both together. Percentages only, apart from the quantity, which only the trade's owner is shown.
 */
public record TradeDTO(UUID id, LocalDate date, String type, UUID accountId, UUID instrumentId, String instrumentName, String ticker,
                       BigDecimal quantity, BigDecimal percentBefore, BigDecimal percentAfter,
                       List<Share> before, List<Share> after, BigDecimal cashBefore, BigDecimal cashAfter) {

    public record Share(UUID instrumentId, String name, String ticker, BigDecimal percent) {
    }
}
