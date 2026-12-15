package com.trackit.investmentservice.mapper;

import com.trackit.investmentservice.dto.HoldingResponseDTO;
import com.trackit.investmentservice.model.Holding;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentPrice;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class HoldingMapper {

    public HoldingResponseDTO toResponseDTO(Holding holding) {
        HoldingResponseDTO response = new HoldingResponseDTO();
        response.setAccountId(holding.accountId().toString());

        Instrument instrument = holding.instrument();
        response.setInstrumentId(instrument.getId().toString());
        response.setInstrumentName(instrument.getName());
        response.setInstrumentTicker(instrument.getTicker());
        response.setIsin(instrument.getIsin());
        response.setInstrumentType(instrument.getInstrumentType().name());
        response.setCountry(instrument.getCountry());

        response.setQuantity(quantity(holding.quantity()));
        response.setMissingQuantity(quantity(holding.missingQuantity()));

        Holding.Amounts amounts = holding.inAccountCurrency();
        response.setCurrency(amounts.currency());
        response.setAvgPurchasePrice(averagePrice(amounts.invested(), holding.quantity()));
        response.setTotalInvested(money(amounts.invested()));
        response.setCurrentValue(money(amounts.value()));
        response.setUnrealizedPnL(money(amounts.unrealizedProfit()));
        response.setUnrealizedPnlPct(percent(amounts.unrealizedProfit(), amounts.invested()));
        response.setRealizedPnL(money(amounts.realizedProfit()));

        Holding.Amounts pln = holding.inPln();
        response.setTotalInvestedPln(money(pln.invested()));
        response.setCurrentValuePln(money(pln.value()));
        response.setUnrealizedPnlPln(money(pln.unrealizedProfit()));
        response.setRealizedPnlPln(money(pln.realizedProfit()));

        InstrumentPrice price = holding.price();
        if (price != null) {
            response.setCurrentPrice(quantity(price.amount()));
            response.setPriceCurrency(price.currency());
            response.setPriceDate(price.date().toString());
            response.setPriceSource(price.source().name());
        }
        return response;
    }

    private String averagePrice(BigDecimal invested, BigDecimal quantity) {
        if (invested == null || quantity.signum() == 0) return null;
        return invested.divide(quantity, 4, RoundingMode.HALF_UP).toPlainString();
    }

    private String percent(BigDecimal profit, BigDecimal invested) {
        if (profit == null || invested.signum() == 0) return null;
        return profit.multiply(BigDecimal.valueOf(100)).divide(invested, 2, RoundingMode.HALF_UP).toPlainString();
    }

    private String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    //Without the zeros that only come from the database column
    private String quantity(BigDecimal value) {
        return value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString();
    }
}
