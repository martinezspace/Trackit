package com.trackit.bankaccountservice.mapper;

import com.trackit.bankaccountservice.dto.BankAccountUpdateDTO;
import com.trackit.bankaccountservice.model.BankAccount;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BankAccountMapperTest {

    private final BankAccountMapper mapper = new BankAccountMapper();

    @Test
    void applyUpdate_renames_withoutSpacesAround() {
        BankAccount account = new BankAccount();
        account.setName("Erste PLN ··2874");

        mapper.applyUpdate(account, rename("  Main account "));

        assertThat(account.getDisplayName()).isEqualTo("Main account");
    }

    @Test
    void applyUpdate_goesBackToTheBanksName_whenTheNewOneIsEmpty() {
        BankAccount account = new BankAccount();
        account.setName("Erste PLN ··2874");
        account.setDisplayName("Main account");

        mapper.applyUpdate(account, rename("   "));

        assertThat(account.getDisplayName()).isNull();
    }

    private static BankAccountUpdateDTO rename(String name) {
        BankAccountUpdateDTO update = new BankAccountUpdateDTO();
        update.setDisplayName(name);
        return update;
    }
}
