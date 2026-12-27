package com.trackit.bankaccountservice.category;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BanksTest {

    @Test
    void of_readsTheBankFromTheNumber_orSaysNothing() {
        assertThat(of("PL61 1090 1014 0000 0712 1981 2874")).isEqualTo("Erste");
        assertThat(of("27114020040000300201355387")).isEqualTo("mBank");
        assertThat(of("LT53 3250 0123 4567 8901")).isEqualTo("Revolut");
        assertThat(of("GB29 REVO 6016 1331 9268 19")).isEqualTo("Revolut");
        assertThat(of("PL61 9999 1014 0000 0712 1981 2874")).isNull();
        assertThat(of("DE89 3704 0044 0532 0130 00")).isNull();
        assertThat(Banks.of(null)).isNull();
    }

    private static String of(String number) {
        return Banks.of(Categoriser.compact(number));
    }
}
