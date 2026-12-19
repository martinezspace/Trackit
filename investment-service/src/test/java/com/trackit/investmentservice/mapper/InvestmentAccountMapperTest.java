package com.trackit.investmentservice.mapper;

import com.trackit.investmentservice.dto.InvestmentAccountUpdateDTO;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.InvestmentAccount;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvestmentAccountMapperTest {

    private final InvestmentAccountMapper mapper =
            new InvestmentAccountMapper(Clock.system(ZoneId.of("Europe/Warsaw")));

    @Test
    void toResponseDTO_givesTheDayItWasClosed_inPolishTime() {
        InvestmentAccount account = account();
        account.setClosedAt(Instant.parse("2026-05-03T22:30:00Z"));

        assertThat(mapper.toResponseDTO(account).getClosedOn()).isEqualTo("2026-05-04");
        assertThat(mapper.toResponseDTO(account).isActive()).isFalse();
    }

    @Test
    void toResponseDTO_hasNoClosingDay_whenItIsOpen() {
        assertThat(mapper.toResponseDTO(account()).getClosedOn()).isNull();
    }

    @Test
    void applyUpdate_renamesWithoutSpacesAround() {
        InvestmentAccountUpdateDTO update = new InvestmentAccountUpdateDTO();
        update.setDisplayName("  Long term ");

        assertThat(mapper.applyUpdate(account(), update).getDisplayName()).isEqualTo("Long term");
    }

    @Test
    void applyUpdate_throwsException_whenTheNameIsBlank() {
        InvestmentAccountUpdateDTO update = new InvestmentAccountUpdateDTO();
        update.setDisplayName("  ");

        assertThatThrownBy(() -> mapper.applyUpdate(account(), update))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("An account needs a name");
    }

    private static InvestmentAccount account() {
        InvestmentAccount account = new InvestmentAccount();
        account.setId(UUID.randomUUID());
        account.setUserId(UUID.randomUUID());
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("XTB");
        account.setDisplayName("Main");
        return account;
    }
}
