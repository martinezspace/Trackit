package com.trackit.bankaccountservice.category;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PayeesTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            //Erste's card payments: the shop without its number or town
            "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 54.20 PLN ZABKA Z1234 K.1 GDANSK | ZABKA",
            "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 9.99 PLN SKLEP MERKUS Gdynia | SKLEP MERKUS",
            "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 84.00 PLN BARTUSCH S.C 80123 Gdansk | BARTUSCH S.C",
            "DOP. MC 522222******2222 PŁATNOŚĆ KARTĄ 31.50 PLN MCDONALDS 12 Gdynia | MCDONALDS",
            "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 18.00 PLN BOLT.EU/O/2412301234 Warsaw | BOLT.EU/O",
            "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 25.00 PLN UBR* PENDING.UBER.COM AMSTERDAM | UBR* PENDING.UBER.COM",
            "DOP. VISA 411111******1111 PRZELEW KARTĄ 500.00 PLN Revolut**1234* Dublin | Revolut",
            //In another currency, with its rate
            "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 12.00 USD 1 USD=3.9876 PLN Playerauctions London | Playerauctions",
            "VISA SEL 411111******1111 PŁATNOŚĆ KARTĄ 4.99 EUR Lidl sagt Danke Grevesmuehlen | Lidl sagt Danke",
            //A cash machine's address isn't whom the money went to
            "DOP. VISA 411111******1111 WYPŁATA Z BANKOMATU KARTĄ 200.00 PLN UL KLONOWA 9C GDANSK | WYPŁATA Z BANKOMATU",
            "DOP. VISA 411111******1111 WPŁATA WE WPŁATOMACIE KARTĄ 300.00 PLN UL KLONOWA 9C GDANSK | WPŁATA WE WPŁATOMACIE",
            //Erste's credit card files: the shop, its town and its country
            "ZABKA Z1234 K.1 GDYNIA PL | ZABKA",
            "LOVEAT GDANSK PL | LOVEAT",
            "APPLE.COM/BILL CORK IE | APPLE.COM/BILL",
            //Bank fees, without dates and card numbers
            "Prowizja za przewalutowanie transakcji dot.karty 411111******1111 | Prowizja za przewalutowanie transakcji dot.karty",
            "Moja nagroda (1% kwoty: 120.50) | Moja nagroda"})
    void of_readsTheShopFromTheDescription_whenThereIsNoOtherParty(String description, String payee) {
        assertThat(Payees.of(null, description)).isEqualTo(payee);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Paymentwall Inc 9th St 100 | Paymentwall Inc",
            "Hyperwallet Systems 200 Market St. San Fransico 94105 | Hyperwallet Systems",
            "JAN KOWALSKI UL. DŁUGA 12B/3 80-001 GDYNIA | JAN KOWALSKI",
            "ANNA NOWAK UL.DŁUGA 1 | ANNA NOWAK",
            "Trading 212 Markets Limited | Trading Markets Limited",
            "Trading 212 Markets Limited, 1 Agias Fylaxeos str., 3025 Limassol, Cypr | Trading Markets Limited",
            "PayU S.A.None Grunwaldzka 186 60-166 Poznan | PayU S.A. Grunwaldzka",
            "Tata | Tata"})
    void of_cleansTheOtherParty_ofItsAddress(String merchant, String payee) {
        assertThat(Payees.of(merchant, "Zakup BLIK ref:12345678901")).isEqualTo(payee);
    }

    @Test
    void of_isNull_whenThereIsNothingToGoBy() {
        assertThat(Payees.of(null, null)).isNull();
        assertThat(Payees.of(" ", "")).isNull();
    }

    @Test
    void key_isTheSame_whateverTheLetterCase() {
        assertThat(Payees.key("Sklep Merkus")).isEqualTo(Payees.key("SKLEP MERKUS"));
    }
}
