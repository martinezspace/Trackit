package com.trackit.bankaccountservice.statement;

//Made-up statements in the layouts of mBank, PKO BP, ING and Revolut
final class OtherStatements {

    private OtherStatements() {
    }

    static final String MBANK_LIST = """
            mBank S.A. Bankowość Detaliczna;
            Skrytka Pocztowa 2108;

            #Klient;
            JAN TESTOWY;

            Lista operacji;

            #Za okres:;
            28.11.2026;02.12.2026;

            #dla rachunków:;
            eKonto - 11114020040000300201355387;
            eKonto walutowe - 22 1140 2004 0000 3002 0135 9999;

            #Lista nie jest dokumentem w rozumieniu art. 7 Ustawy Prawo Bankowe;

            #Waluta;#Wpływy;#Wydatki;
            PLN;6 593,21;-1 022,15;

            #Data operacji;#Opis operacji;#Rachunek;#Kategoria;#Kwota;
            2026-12-02;"SKLEP TESTOWY 9  /MIASTO                    ZAKUP PRZY UŻYCIU KARTY             transakcja nierozliczona";"eKonto 1111 ... 5387";"Żywność i chemia domowa";-5,00 PLN;;
            2026-12-01;"SKLEP TESTOWY 12  /MIASTO                   ZAKUP PRZY UŻYCIU KARTY  ";"eKonto 1111 ... 5387";"Żywność i chemia domowa";-1 022,15 PLN;;
            2026-12-01;"OPŁATA ZA PROWADZENIE RACHUNKU  ";"eKonto walutowe 2211 ... 9999";"Opłaty";-3,00 EUR;;
            2026-11-30;"BLIK P2P-PRZYCHODZĄCY  ANNA NOWAK  ";"eKonto 1111 ... 5387";"Wpływy";50,00 PLN;;
            2026-11-28;"FIRMA TESTOWA SP. Z O.O., WYNAGRODZENIE  PRZELEW ZEWNĘTRZNY PRZYCHODZĄCY   33109010140000071219812874";"eKonto 1111 ... 5387";"Wpływy";6 543,21 PLN;;
            """;

    static final String MBANK_STATEMENT = """
            mBank S.A.;
            #Klient;
            JAN TESTOWY;
            #Waluta;
            PLN;
            #Numer rachunku;
            11 1140 2004 0000 3002 0135 5387;

            #Data operacji;#Data księgowania;#Opis operacji;#Tytuł;#Nadawca/Odbiorca;#Numer konta;#Kwota;#Saldo po operacji;
            2026-11-02;2026-11-02;PRZELEW ZEWNĘTRZNY PRZYCHODZĄCY;"CZYNSZ";"JAN NOWAK  UL.PROSTA 1  00-001 MIASTO";'33109010140000071219812874';1 000,00;1 200,00;
            2026-11-03;2026-11-05;OPŁATA ZA KARTĘ;"";"  ";'';-12,50;1 187,50;

            ;;;;;;#Saldo końcowe;1 187,50 PLN;
            """;

    static final String PKO = """
            "Data operacji","Data waluty","Typ transakcji","Kwota","Waluta","Saldo po transakcji","Opis transakcji","","","",""
            "","2026-12-04","Blokada","-10.00","PLN","","Tytuł : 000999","Lokalizacja : Adres : SKLEP TESTOWY 9 Miasto : MIASTO Kraj : POLSKA","","",""
            "2026-12-03","2026-12-03","Opłata za kartę","-2.00","PLN","+1906.80","","","","",""
            "2026-12-02","2026-12-01","Płatność kartą","-45.60","PLN","+1908.80","Tytuł : 000123 74230","Lokalizacja : Adres : SKLEP TESTOWY 12 Miasto : MIASTO Kraj : POLSKA","Data wykonania : 2026-12-01","Oryginalna kwota operacji : 45.60","Numer karty : 123456******1234"
            "2026-12-01","2026-12-01","Przelew na konto","+1500.00","PLN","+1954.40","Rachunek nadawcy : 33 1090 1014 0000 0712 1981 2874","Nazwa nadawcy : ANNA NOWAK","Adres nadawcy : UL. PROSTA 1 00-001 MIASTO","Tytuł : CZYNSZ",""
            """;

    static final String ING = """
            "Lista transakcji";;;;"ING Bank Śląski S.A. ul. Sokolska 34, 40-086 Katowice"
            "Dokument nr 1";
            "Wygenerowany dnia:";;"2026-12-05";

            "Dane Użytkownika:";;"Wybrane rachunki:"
            "JAN TESTOWY";;"Konto z Lwem Direct (PLN)";;"11 1050 0099 7603 1234 5678 9123";
            ;;"Oszczędnościowe (PLN)";;"22 1050 0099 7603 1234 5678 0000";

            "Data transakcji";"Data księgowania";"Dane kontrahenta";"Tytuł";"Nr rachunku";"Nazwa banku";"Szczegóły";"Nr transakcji";"Kwota transakcji (waluta rachunku)";"Waluta";"Kwota blokady/zwolnienie blokady";"Waluta";"Kwota płatności w walucie";"Waluta";"Konto";"Saldo po transakcji";"Waluta";
            2026-12-05;;"SKLEP TESTOWY 9  MIASTO  POL";"Płatność kartą";;;;;;;-10,00;PLN;;;"Konto z Lwem Direct (PLN)";;;
            2026-12-02;2026-12-04;" SKLEP TESTOWY  MIASTO  POL ";" Płatność kartą 02.12.2026 Nr karty 1234xx1234";'';;"TR.KART";'202633900000000001';-19,99;PLN;;;;;"Konto z Lwem Direct (PLN)";5080,01;PLN;
            2026-12-02;2026-12-02;"JAN TESTOWY";"Oszczędzanie";;;"PRZELEW";'202633900000000003';200,00;PLN;;;;;"Oszczędnościowe (PLN)";200,00;PLN;
            2026-12-01;2026-12-01;"FIRMA TESTOWA  UL. PROSTA 1";"Wynagrodzenie";'33 1090 1014 0000 0712 1981 2874 ';"Bank";"PRZELEW";'202633900000000002';5000,00;PLN;;;;;"Konto z Lwem Direct (PLN)";5100,00;PLN;

            "Dokument ma charakter informacyjny, nie stanowi dowodu księgowego";
            """;

    static final String REVOLUT = """
            Type,Product,Started Date,Completed Date,Description,Amount,Fee,Currency,State,Balance
            TOPUP,Current,2026-12-01 10:00:00,2026-12-01 10:00:05,Top-Up by *1234,100.00,0.00,PLN,COMPLETED,100.00
            TRANSFER,Current,2026-12-02 11:00:00,2026-12-02 11:00:00,To Anna Nowak,-20.00,1.00,PLN,COMPLETED,79.00
            CARD_PAYMENT,Current,2026-12-02 12:00:00,,Sklep Testowy,-7.00,0.00,PLN,REVERTED,
            CARD_PAYMENT,Current,2026-12-02 12:00:00,2026-12-04 09:00:00,Sklep Testowy,-9.00,0.00,PLN,COMPLETED,70.00
            TRANSFER,Savings,2026-12-03 12:00:00,2026-12-03 12:00:00,Pocket,5.00,0.00,PLN,COMPLETED,5.00
            CARD_PAYMENT,Current,2026-12-04 12:00:00,2026-12-04 12:00:00,Sklep Testowy,-1.00,0.00,PLN,SOMETHING,69.00
            CARD_PAYMENT,Current,2026-12-05 12:00:00,,Sklep Testowy,-3.00,0.00,PLN,PENDING,
            """;
}
