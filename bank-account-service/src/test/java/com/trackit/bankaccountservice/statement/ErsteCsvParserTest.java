package com.trackit.bankaccountservice.statement;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;

import static com.trackit.bankaccountservice.statement.ErsteStatements.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class ErsteCsvParserTest {

    private final ErsteCsvParser parser = new ErsteCsvParser();

    @Test
    void parse_readsTheAccountAndItsRows_oldestFirst() {
        ParsedStatement statement = parse(THREE_ROWS);

        assertThat(statement.iban()).isEqualTo("PL" + NUMBER);
        //Without the address after it
        assertThat(statement.owner()).isEqualTo("JAN TESTOWY");
        assertThat(statement.currency()).isEqualTo("PLN");
        assertThat(statement.failed()).isEmpty();
        assertThat(statement.rows()).extracting(StatementRow::rowNumber, StatementRow::amount, StatementRow::balanceAfter)
                .containsExactly(tuple(4, new BigDecimal("1000.00"), new BigDecimal("1000.00")),
                        tuple(3, new BigDecimal("-50.00"), new BigDecimal("950.00")),
                        tuple(2, new BigDecimal("200.00"), new BigDecimal("1150.00")));
    }

    @Test
    void parse_keepsBothDays_andTheOtherParty() {
        StatementRow card = parse(THREE_ROWS).rows().get(1);

        assertThat(card.bookedOn()).isEqualTo(LocalDate.of(2026, 2, 4));
        assertThat(card.madeOn()).isEqualTo(LocalDate.of(2026, 2, 2));
        assertThat(card.counterparty()).isNull();
        assertThat(card.counterpartyAccount()).isNull();

        StatementRow transfer = parse(THREE_ROWS).rows().get(2);
        assertThat(transfer.counterparty()).isEqualTo("Firma Testowa");
        assertThat(transfer.counterpartyAccount()).isEqualTo("PL22114020040000300201355387");
    }

    @Test
    void parse_readsNamesWithQuotesTheBankDoesntEscape() {
        ParsedStatement statement = parse(ACCOUNT
                + "05-02-2026,05-02-2026,Przelew dla \"Firma Testowa\" sp. z o.o.,\"Firma Testowa\" sp. z o.o.,,\"-5,00\",\"995,00\",1,\n"
                + "02-01-2026,02-01-2026,Wpłata,,,\"1 000,00\",\"1 000,00\",2,\n");

        assertThat(statement.failed()).isEmpty();
        StatementRow row = statement.rows().getLast();
        assertThat(row.description()).isEqualTo("Przelew dla \"Firma Testowa\" sp. z o.o.");
        assertThat(row.counterparty()).isEqualTo("Firma Testowa sp. z o.o.");
        assertThat(row.amount()).isEqualByComparingTo("-5");
    }

    @Test
    void parse_listsARowThatCantBeRead_withoutStopping() {
        ParsedStatement statement = parse(ACCOUNT
                + "05-02-2026,05-02-2026,Przelew,,,\"lots\",\"1 150,00\",1,\n"
                + "02-01-2026,02-01-2026,Wpłata,,,\"1 000,00\",\"1 000,00\",2,\n"
                + "too,short\n");

        assertThat(statement.rows()).hasSize(1);
        assertThat(statement.failed()).extracting(ParsedStatement.RowFailure::rowNumber).containsExactly(2, 4);
        assertThat(statement.failed()).allSatisfy(failure -> assertThat(failure.reason()).doesNotContain("lots"));
    }

    @Test
    void parse_throwsException_whenTheFirstLineDoesntNameAnAccount() {
        assertThatThrownBy(() -> parse("Data,Opis,Kwota\n01-01-2026,Wpłata,\"1,00\"\n"))
                .isInstanceOf(StatementFormatException.class)
                .hasMessage("This isn't an Erste statement: its first line doesn't name an account");
    }

    @Test
    void parse_throwsException_whenTheFileIsEmpty() {
        assertThatThrownBy(() -> parse("")).isInstanceOf(StatementFormatException.class);
    }

    private ParsedStatement parse(String content) {
        return parser.parse(new ByteArrayInputStream(bytes(content)));
    }
}
