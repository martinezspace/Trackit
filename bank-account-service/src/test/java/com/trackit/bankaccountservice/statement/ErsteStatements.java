package com.trackit.bankaccountservice.statement;

import java.nio.charset.StandardCharsets;

//Made-up statements in Erste's layout: the account first, then the newest transaction first
final class ErsteStatements {

    static final String NUMBER = "11109010140000071219812874";
    static final String ACCOUNT = "2026-03-10,01-01-2026,'11 1090 1014 0000 0712 1981 2874,JAN TESTOWY UL. PROSTA 1 00-001 MIASTO,PLN,\"1 150,00\",\"1 150,00\",3,\n";

    private ErsteStatements() {
    }

    //1000 in, then a card payment and a transfer, so the balance goes 1000, 950, 1150
    static final String THREE_ROWS = ACCOUNT
            + "05-02-2026,05-02-2026,Przelew przychodzący,Firma Testowa,'22 1140 2004 0000 3002 0135 5387,\"200,00\",\"1 150,00\",1,\n"
            + "04-02-2026,02-02-2026,DOP. VISA 4111******1111 PŁATNOŚĆ KARTĄ 50.00 PLN SKLEP TESTOWY,,,\"-50,00\",\"950,00\",2,\n"
            + "02-01-2026,02-01-2026,Wpłata,,,\"1 000,00\",\"1 000,00\",3,\n";

    static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }
}
