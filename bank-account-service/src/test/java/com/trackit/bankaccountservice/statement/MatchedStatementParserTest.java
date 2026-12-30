package com.trackit.bankaccountservice.statement;

import com.trackit.tables.ColumnMatch;
import com.trackit.tables.MatchedFile;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

//Everything here is guessed from the names of the columns, unless a test says otherwise
class MatchedStatementParserTest {

    @Test
    void parse_readsAPolishStatement() {
        ParsedStatement statement = parse("""
                Bank Zmyślony;;;;;;;
                Data księgowania;Data transakcji;Typ operacji;Tytuł;Nadawca / Odbiorca;Nr rachunku;Kwota;Waluta;Saldo
                05.02.2026;03.02.2026;Płatność kartą;Zakupy;SKLEP;;-50,00;PLN;950,00
                04.02.2026;04.02.2026;Przelew;Czynsz;Jan Zmyślony;12 3456 7890 1234 5678 9012 3456;1 000,00;PLN;1 000,00
                """);

        assertThat(statement.currency()).isEqualTo("PLN");
        assertThat(statement.failed()).isEmpty();
        //Oldest first. The kind of payment isn't about its direction, so it's part of the description.
        assertThat(statement.rows()).extracting(row -> row.bookedOn().toString(), row -> row.madeOn().toString(), StatementRow::description,
                        StatementRow::counterparty, row -> row.amount().toPlainString(), row -> row.balanceAfter().toPlainString())
                .containsExactly(tuple("2026-02-04", "2026-02-04", "Przelew Czynsz", "Jan Zmyślony", "1000.00", "1000.00"),
                        tuple("2026-02-05", "2026-02-03", "Płatność kartą Zakupy", "SKLEP", "-50.00", "950.00"));
        assertThat(statement.rows().getFirst().counterpartyAccount()).isEqualTo("PL12345678901234567890123456");
    }

    @Test
    void parse_readsMoneyInAndOut_fromColumnsOfTheirOwn() {
        ParsedStatement statement = parse("""
                Date,Description,Paid out,Paid in,Balance
                01/02/2026,Shop,12.50,,87.50
                02/02/2026,Salary,,"1,000.00","1,087.50"
                03/02/2026,Note,,,"1,087.50"
                """);

        assertThat(statement.rows()).extracting(row -> row.amount().toPlainString()).containsExactly("-12.50", "1000.00");
        assertThat(statement.failed()).extracting(ParsedStatement.RowFailure::rowNumber).containsExactly(4);
    }

    @Test
    void parse_tellsTheDirectionByAWord_andLeavesOutWhatIsntSettled() {
        ParsedStatement statement = parse("""
                Date,Amount,Debit/Credit,Name
                2026-02-01,12.50,DBIT,Shop
                2026-02-02,20.00,CRDT,Friend
                2026-02-03,5.00,PENDING,Shop
                """);

        assertThat(statement.rows()).extracting(row -> row.amount().toPlainString()).containsExactly("-12.50", "20.00");
        assertThat(statement.pending()).isEqualTo(1);
    }

    @Test
    void parse_refusesRowsInAnotherCurrency_andTakesTheMostCommonOneForANewAccount() {
        String file = "Date,Amount\n2026-02-01,€5.00\n2026-02-02,€6.00\n2026-02-03,$7.00\n";

        assertThat(parse(file).currency()).isEqualTo("EUR");
        assertThat(parse(file).failed()).containsExactly(new ParsedStatement.RowFailure(4, MatchedStatementParser.OTHER_CURRENCY));
        assertThat(MatchedStatementParser.parse(match(file, ColumnMatch.NOTHING), "USD").rows()).hasSize(1);
    }

    @Test
    void parse_saysWhichRowsCantBeRead() {
        ParsedStatement statement = MatchedStatementParser.parse(match("Date,Amount\n2026-02-01,5.00\nTotal,5.00\n,5.00\n2026-02-02,x\n",
                new ColumnMatch(0, 1, Map.of(0, "DATE", 1, "AMOUNT"), null, null, null)), null);

        assertThat(statement.rows()).hasSize(1);
        assertThat(statement.failed()).extracting(ParsedStatement.RowFailure::rowNumber).containsExactly(3, 5);
    }

    @Test
    void missing_namesWhatCantBeDoneWithout() {
        assertThat(StatementFields.missing(match("One,Two\na,b\n", ColumnMatch.NOTHING))).isEqualTo(List.of("DATE", "AMOUNT"));
        assertThat(StatementFields.RULES.meanings()).extracting(meaning -> StatementFields.Kind.valueOf(meaning.name()))
                .containsExactlyInAnyOrder(StatementFields.Kind.values());
    }

    private static ParsedStatement parse(String text) {
        MatchedFile file = match(text, ColumnMatch.NOTHING);
        assertThat(StatementFields.missing(file)).isEmpty();
        return MatchedStatementParser.parse(file, null);
    }

    private static MatchedFile match(String text, ColumnMatch asked) {
        return MatchedFile.of(text.getBytes(StandardCharsets.UTF_8), asked, StatementFields.RULES, fingerprint -> Optional.empty());
    }
}
