package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.MonthlyInvestmentsResponseDTO.MonthDTO;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.FxRate;
import com.trackit.analyticsservice.model.InvestmentFlow;
import com.trackit.analyticsservice.repository.FxRateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ChartTest
@Import(InvestmentFlowService.class)
class InvestmentFlowServiceTest {

    @Autowired
    private InvestmentFlowService investmentFlowService;
    @Autowired
    private SnapshotStore snapshotStore;
    @Autowired
    private FxRateRepository fxRateRepository;

    private final UUID userId = UUID.randomUUID();
    private final UUID pln = UUID.randomUUID();
    private final UUID eur = UUID.randomUUID();

    @Test
    void getMonths_addsUpEveryAccount_atTheRateOfEachDay() {
        fxRateRepository.saveNew(List.of(new FxRate("EUR", LocalDate.of(2026, 1, 1), new BigDecimal("4.00"))));

        List<MonthDTO> months = months(
                flow(pln, "2026-01-05", "1000", "200", "10", "1", "2", "3", "-40"),
                flow(eur, "2026-01-07", "100", "0", "0", "0", "0", "0", "5"),
                flow(pln, "2026-03-01", "50", "0", "0", "0", "0", "0", "0"));

        assertThat(months).extracting(MonthDTO::getMonth).containsExactly("2026-01", "2026-02", "2026-03");
        MonthDTO january = months.get(0);
        assertThat(january.getDeposits()).isEqualTo("1400.00");
        assertThat(january.getWithdrawals()).isEqualTo("200.00");
        assertThat(january.getInvested()).isEqualTo("1200.00");
        assertThat(january.getDividends()).isEqualTo("10.00");
        assertThat(january.getInterest()).isEqualTo("1.00");
        assertThat(january.getFees()).isEqualTo("2.00");
        assertThat(january.getTaxes()).isEqualTo("3.00");
        assertThat(january.getRealizedProfit()).isEqualTo("-20.00");
        assertThat(months.get(1).getInvested()).isEqualTo("0.00");
    }

    @Test
    void getMonths_leavesOnlyTheUnknownAmountEmpty() {
        List<MonthDTO> months = months(
                flow(pln, "2026-01-05", "1000", "0", "0", "0", "0", "0", null),
                flow(eur, "2026-01-05", "0", "0", "7", "0", "0", "0", "0"));

        assertThat(months).singleElement().satisfies(month -> {
            assertThat(month.getInvested()).isEqualTo("1000.00");
            assertThat(month.getRealizedProfit()).isNull();
            //There is no EUR rate
            assertThat(month.getDividends()).isNull();
        });
    }

    private List<MonthDTO> months(InvestmentFlow... flows) {
        snapshotStore.replaceInvestments(userId, List.of(account(pln, "PLN"), account(eur, "EUR")), List.of(),
                List.of(flows), List.of());
        return investmentFlowService.getMonths(userId, null, null, "PLN", null).getMonths();
    }

    private Account account(UUID id, String currency) {
        return new Account(id, userId, AccountSource.INVESTMENT, "IKE", "Broker", currency, false);
    }

    private static InvestmentFlow flow(UUID account, String date, String deposits, String withdrawals, String dividends,
                                       String interest, String fees, String taxes, String profit) {
        return new InvestmentFlow(account, LocalDate.parse(date), new BigDecimal(deposits), new BigDecimal(withdrawals),
                new BigDecimal(dividends), new BigDecimal(interest), new BigDecimal(fees), new BigDecimal(taxes),
                profit == null ? null : new BigDecimal(profit));
    }
}
