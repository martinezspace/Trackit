package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.NetWorthResponseDTO;
import com.trackit.analyticsservice.dto.response.NetWorthResponseDTO.AccountDTO;
import com.trackit.analyticsservice.dto.response.NetWorthResponseDTO.DayDTO;
import com.trackit.analyticsservice.exception.ResourceNotFoundException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.model.FxRate;
import com.trackit.analyticsservice.repository.AccountValueRepository;
import com.trackit.analyticsservice.repository.FxRateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.trackit.analyticsservice.model.AccountSource.BANK;
import static com.trackit.analyticsservice.model.AccountSource.INVESTMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import({NetWorthService.class, AccountValueRepository.class, FxRateRepository.class})
class NetWorthServiceTest {

    @Autowired
    private NetWorthService netWorthService;
    @Autowired
    private AccountValueRepository accountValueRepository;
    @Autowired
    private FxRateRepository fxRateRepository;

    private final UUID userId = UUID.randomUUID();

    @Test
    void getNetWorth_addsUpEveryAccount() {
        save(INVESTMENT, account("PLN", false, "100.00", "110.00"), account("PLN", false, "1.00", "2.00"));
        save(BANK, account("PLN", false, "50.00", "40.00"));

        NetWorthResponseDTO netWorth = all("PLN");

        assertThat(netWorth.getCurrency()).isEqualTo("PLN");
        assertThat(netWorth.getDays()).extracting(DayDTO::getDate).containsExactly("2026-01-01", "2026-01-02");
        assertThat(netWorth.getDays()).extracting(DayDTO::getInvestments).containsExactly("101.00", "112.00");
        assertThat(netWorth.getDays()).extracting(DayDTO::getBank).containsExactly("50.00", "40.00");
        assertThat(netWorth.getDays()).extracting(DayDTO::getNetWorth).containsExactly("151.00", "152.00");
    }

    //N8: these used to be added together as if they were the same currency
    @Test
    void getNetWorth_convertsWithTheRateOfEachDay() {
        rate("EUR", 1, "4.00");
        rate("EUR", 3, "5.00");
        rate("USD", 1, "2.00");
        save(BANK, account("EUR", false, "100.00", "100.00", "100.00"), account("PLN", false, "10.00", "10.00", "10.00"));

        assertThat(all("PLN").getDays()).extracting(DayDTO::getNetWorth).containsExactly("410.00", "410.00", "510.00");
        assertThat(all("USD").getDays()).extracting(DayDTO::getNetWorth).containsExactly("205.00", "205.00", "255.00");
    }

    @Test
    void getNetWorth_subtractsDebts() {
        save(BANK, account("PLN", false, "100.00"), account("PLN", false, "-30.00"));

        assertThat(all("PLN").getDays()).extracting(DayDTO::getNetWorth).containsExactly("70.00");
    }

    @Test
    void getNetWorth_keepsTheLastValue_untilANewerOneArrives() {
        save(INVESTMENT, account("PLN", false, "1.00", "2.00", "3.00"));
        save(BANK, account("PLN", false, "50.00"));

        assertThat(all("PLN").getDays()).extracting(DayDTO::getNetWorth).containsExactly("51.00", "52.00", "53.00");
    }

    @Test
    void getNetWorth_stopsCountingAClosedAccount_butKeepsItsPast() {
        save(INVESTMENT, account("PLN", false, "1.00", "2.00", "3.00"), account("PLN", true, "50.00", "60.00"));

        assertThat(all("PLN").getDays()).extracting(DayDTO::getNetWorth).containsExactly("51.00", "62.00", "3.00");
    }

    @Test
    void getNetWorth_isUnknown_whenOneValueIs() {
        save(INVESTMENT, account("PLN", false, (String) null, "100.00"));
        save(BANK, account("PLN", false, "50.00", "50.00"));

        List<DayDTO> days = all("PLN").getDays();

        assertThat(days).extracting(DayDTO::getInvestments).containsExactly(null, "100.00");
        assertThat(days).extracting(DayDTO::getBank).containsExactly("50.00", "50.00");
        assertThat(days).extracting(DayDTO::getNetWorth).containsExactly(null, "150.00");
    }

    @Test
    void getNetWorth_isUnknown_whenThereIsNoRate() {
        save(BANK, account("EUR", false, "100.00", "100.00"));
        rate("EUR", 2, "4.00");

        assertThat(all("PLN").getDays()).extracting(DayDTO::getNetWorth).containsExactly(null, "400.00");
    }

    @Test
    void getNetWorth_showsHowFreshEachAccountIs() {
        save(INVESTMENT, account("EUR", false, "1.00", "2.00"));
        save(BANK, account("PLN", false));

        List<AccountDTO> accounts = all("EUR").getAccounts();

        assertThat(accounts).extracting(AccountDTO::getSource).containsExactly("BANK", "INVESTMENT");
        assertThat(accounts).extracting(AccountDTO::getFirstDate).containsExactly(null, "2026-01-01");
        assertThat(accounts).extracting(AccountDTO::getLastDate).containsExactly(null, "2026-01-02");
        assertThat(accounts).extracting(AccountDTO::getLatestValue).containsExactly(null, "2.00");
    }

    @Test
    void getNetWorth_returnsOnlyTheChosenDaysAndAccounts() {
        TestAccount chosen = account("PLN", false, "1.00", "2.00", "3.00", "4.00");
        save(INVESTMENT, chosen, account("PLN", false, "90.00", "90.00", "90.00", "90.00"));

        NetWorthResponseDTO netWorth = netWorthService.getNetWorth(userId, day(2), day(3), "PLN", Set.of(chosen.id()));

        assertThat(netWorth.getAccounts()).hasSize(1);
        assertThat(netWorth.getDays()).extracting(DayDTO::getNetWorth).containsExactly("2.00", "3.00");
    }

    @Test
    void getNetWorth_isEmpty_whenNothingWasSyncedYet() {
        assertThat(all("PLN").getAccounts()).isEmpty();
        assertThat(all("PLN").getDays()).isEmpty();
    }

    @Test
    void getNetWorth_throwsException_whenAccountBelongsToSomeoneElse() {
        TestAccount account = account("PLN", false, "1.00");
        save(BANK, account);

        assertThatThrownBy(() -> netWorthService.getNetWorth(
                UUID.randomUUID(), null, null, "PLN", Set.of(account.id())))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getNetWorth_throwsException_whenRequestIsWrong() {
        assertThatThrownBy(() -> netWorthService.getNetWorth(userId, day(2), day(1), "PLN", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> all("zloty")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency");
    }

    private record TestAccount(UUID id, String currency, boolean closed, String[] values) {}

    //One value per day since 1 January
    private static TestAccount account(String currency, boolean closed, String... values) {
        return new TestAccount(UUID.randomUUID(), currency, closed, values);
    }

    private void save(AccountSource source, TestAccount... testAccounts) {
        List<Account> accounts = new ArrayList<>();
        List<DailyValue> values = new ArrayList<>();
        for (TestAccount account : testAccounts) {
            accounts.add(new Account(account.id(), userId, source, "TYPE", "Name", account.currency(), account.closed()));
            for (int i = 0; i < account.values().length; i++) {
                String value = account.values()[i];
                values.add(new DailyValue(account.id(), day(i + 1), value == null ? null : new BigDecimal(value)));
            }
        }
        accountValueRepository.replace(userId, source, accounts, values);
    }

    private void rate(String currency, int day, String plnRate) {
        fxRateRepository.saveNew(List.of(new FxRate(currency, day(day), new BigDecimal(plnRate))));
    }

    private NetWorthResponseDTO all(String currency) {
        return netWorthService.getNetWorth(userId, null, null, currency, null);
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 1, day);
    }
}
