// The backend explains problems in English. These are the Polish versions, with {} standing for a part in quotes.
// A sentence that's missing here is shown in English.
const polish: Record<string, string> = {
  "The demo can't do this. It works once you have an account.": 'W wersji demo to nie działa. Zadziała, gdy będziesz mieć konto.',
  'You have no profile yet': 'Nie masz jeszcze profilu',
  'That handle is already taken': 'Ta nazwa użytkownika jest już zajęta',
  'Make your profile first': 'Najpierw utwórz profil',
  "You can't follow yourself": 'Nie możesz obserwować siebie',
  "You can't invite yourself": 'Nie możesz zaprosić siebie',
  'You already have a partner. End that first': 'Masz już z kimś wspólne finanse. Najpierw je zakończ',
  'Withdraw your other invitation first': 'Najpierw wycofaj drugie zaproszenie',
  'They already invited you. Answer their invitation': 'Ta osoba już Cię zaprosiła. Odpowiedz na zaproszenie',
  'That invitation is gone': 'Tego zaproszenia już nie ma',
  "That account can't be found": 'Nie można znaleźć tego konta',
  "Your accounts can't be read right now. Try again in a moment.": 'Nie można teraz odczytać Twoich kont. Spróbuj ponownie za chwilę.',
  "You don't share a household": 'Nie macie wspólnych finansów',
  'Choose how much of each account to share': 'Wybierz, ile z każdego konta chcesz udostępnić',
  "What you share can't be read right now. Try again in a moment.": 'Nie można teraz odczytać wspólnych finansów. Spróbuj ponownie za chwilę.',
  "You can't block yourself": 'Nie możesz zablokować siebie',
  "That person can't be found": 'Nie można znaleźć tej osoby',
  'That request is gone': 'Tej prośby już nie ma',
  'Only their followers see their numbers': 'Tylko obserwujący widzą liczby tej osoby',
  'The main currency is PLN, EUR or USD': 'Główna waluta to PLN, EUR lub USD',
  'A handle is 3 to 30 letters, digits, dots or underscores': 'Nazwa użytkownika to od 3 do 30 liter, cyfr, kropek lub podkreśleń',
  'A name is needed': 'Podaj imię',
  'A name can be at most 60 characters': 'Imię może mieć najwyżej 60 znaków',
  'A bio can be at most 300 characters': 'Opis może mieć najwyżej 300 znaków',
  "This file can't be read as CSV or Excel": 'Tego pliku nie da się odczytać jako CSV ani Excel',
  'This file has more than 50,000 rows. Export a shorter period.': 'Ten plik ma ponad 50 000 wierszy. Pobierz krótszy okres.',
  'There are no rows below the names of the columns': 'Pod nazwami kolumn nie ma żadnych wierszy',
  "Two columns can't mean the same": 'Dwie kolumny nie mogą znaczyć tego samego',
  "Not every column that's needed is matched": 'Brakuje kolumny, bez której pliku nie da się odczytać',
  'The row has no date': 'Wiersz nie ma daty',
  "The date in this row can't be read": 'Nie można odczytać daty w tym wierszu',
  "The time in this row can't be read": 'Nie można odczytać godziny w tym wierszu',
  "A number in this row can't be read": 'Nie można odczytać liczby w tym wierszu',
  'The row has no amount': 'Wiersz nie ma kwoty',
  'No money moved in this row': 'Ten wiersz nie dotyczy pieniędzy',
  "The trade doesn't say which share it's of": 'Nie wiadomo, jakich akcji dotyczy ta transakcja',
  'The trade has no quantity': 'Transakcja nie ma liczby akcji',
  'The trade has no price': 'Transakcja nie ma ceny',
  'The trade has no amount': 'Transakcja nie ma kwoty',
  "The ISIN isn't one": 'To nie jest poprawny ISIN',
  "The row doesn't say what kind it is": 'Wiersz nie mówi, co to za transakcja',
  'You chose to leave out this kind of row': 'Wybrano pominięcie takich wierszy',
  'This row is in another currency than the account': 'Ten wiersz jest w innej walucie niż konto',
  'A new account needs a name of at most 100 characters': 'Nowe konto potrzebuje nazwy, najwyżej 100 znaków',
  "The budget can't start on that day": 'Budżet nie może zacząć się tego dnia',
  'A category can have only one limit': 'Kategoria może mieć tylko jeden limit',
  'Only spending can have a limit': 'Limit mogą mieć tylko wydatki',
  'Choose a month or a week, and the limits': 'Wybierz miesiąc albo tydzień i limity',
  'Choose a category for each limit': 'Wybierz kategorię dla każdego limitu',
  'You already have this goal': 'Masz już ten cel',
  "A goal can't become another kind": 'Nie można zmienić rodzaju celu',
  'A goal needs a name': 'Cel musi mieć nazwę',
  'Say how many months it should be enough for': 'Podaj, na ile miesięcy ma wystarczyć',
  'Say how much you want to save': 'Podaj, ile chcesz oszczędzić',
  'An account needs to be a bank or an investment account': 'Konto musi być bankowe albo inwestycyjne',
  'A limit is an amount from 0 up': 'Limit to kwota od 0 w górę',
  "The request can't be read": 'Nie da się odczytać żądania',
  "Corrections aren't supported yet": 'Korekty nie są jeszcze obsługiwane',
  // Said by imports from before moving them was supported
  "Moving shares to another broker isn't supported yet": 'Przenoszenie akcji do innego brokera nie jest jeszcze obsługiwane',
  "Moving shares from another broker isn't supported yet": 'Przenoszenie akcji od innego brokera nie jest jeszcze obsługiwane',
  "The currency conversion doesn't say what was exchanged": 'Wymiana waluty nie mówi, co na co wymieniono',
  "Moves inside the same account don't change it": 'Przesunięcia w ramach jednego konta niczego nie zmieniają',
  "The total isn't a transaction": 'Wiersz z sumą to nie transakcja',
  "{} isn't supported yet": '{} nie jest jeszcze obsługiwane',
  "{} is a kind of row TrackIt doesn't know": '{} to rodzaj wiersza, którego TrackOwn nie zna',
  "This is a kind of row TrackIt doesn't know": 'To rodzaj wiersza, którego TrackOwn nie zna',
  'TrackIt holds a different number of these shares than the broker lists':
    'TrackOwn ma inną liczbę tych akcji, niż podaje broker',
  'The broker lists shares that TrackIt has no record of': 'Broker podaje akcje, o których TrackOwn nic nie wie',
  "These have different ISINs, so they aren't the same instrument":
    'Mają różne numery ISIN, więc to nie jest ten sam instrument',
  'Merge the other way round, so that the one with an ISIN stays':
    'Połącz je odwrotnie, żeby został ten z numerem ISIN',
  'The instrument that stays is missing a share split of the other one':
    'Instrument, który zostaje, nie zna podziału akcji tego drugiego',
  'The instrument that stays is already merged into another one':
    'Instrument, który zostaje, jest już połączony z innym',
  "Treasury bonds are added with their series, and can't be changed": 'Obligacje skarbowe dodaje się z ich serią i nie można ich zmienić',
  'Remove the bonds instead of one of their transactions': 'Usuń obligacje zamiast jednej z ich transakcji',
  'Bonds can only be added to an account for treasury bonds': 'Obligacje można dodać tylko do konta na obligacje skarbowe',
  'This account is closed. Reopen it first.': 'To konto jest zamknięte. Najpierw otwórz je ponownie.',
  "TrackIt doesn't know this kind of bond": 'TrackOwn nie zna takich obligacji',
  "This series wasn't sold on that day": 'Tej serii nie sprzedawano tego dnia',
  "The price of an exchange isn't known for this series": 'Cena zamiany nie jest znana dla tej serii',
  "TrackIt doesn't know which bonds were sold in that month": 'TrackOwn nie wie, jakie obligacje sprzedawano w tym miesiącu',
  "The day can't be in the future": 'Ten dzień nie może być w przyszłości',
  "The day has to be after the bonds were bought and before they're due": 'Ten dzień musi być po zakupie, a przed terminem wykupu',
  'Give both the day and the price of the purchase, or neither': 'Podaj dzień i cenę zakupu albo żadne z nich',
  "Say what it's worth. TrackIt can estimate only flats, from their address and area.":
    'Podaj, ile jest warte. TrackOwn potrafi wycenić tylko mieszkania, na podstawie adresu i powierzchni.',
  "Without its address and area, first type in what it's worth": 'Bez adresu i powierzchni wpisz najpierw, ile jest warte',
  'Type in your own value instead of removing an estimate': 'Zamiast usuwać wycenę, wpisz własną wartość',
  'It needs at least one value': 'Potrzebna jest co najmniej jedna wartość',
  'Only a flat with an address and an area can be estimated': 'Wycenić można tylko mieszkanie z adresem i powierzchnią',
  "It's sold already": 'To mieszkanie jest już sprzedane',
  'The day is too long ago': 'Ten dzień jest zbyt dawno temu',
  "The address lookup isn't answering. Try again in a moment.": 'Wyszukiwarka adresów nie odpowiada. Spróbuj ponownie za chwilę.',
  "The register of prices isn't answering. Try again in a moment.": 'Rejestr cen nie odpowiada. Spróbuj ponownie za chwilę.',
  "There aren't that many of these bonds left": 'Nie ma już tylu tych obligacji',
  "What these bonds were worth that day isn't known yet. Try again in a few days.": 'Nie wiadomo jeszcze, ile te obligacje były warte tego dnia. Spróbuj ponownie za kilka dni.',
  'The trade has no ISIN': 'Transakcja nie ma numeru ISIN',
  'The trade has no ticker': 'Transakcja nie ma symbolu spółki',
  'The trade has no quantity or price': 'Transakcja nie ma liczby akcji lub ceny',
  'The trade has no price currency': 'Transakcja nie ma waluty ceny',
  'The comment has no quantity and price': 'W komentarzu brakuje liczby akcji i ceny',
  'The shares moved from another broker have no quantity': 'Akcje przeniesione od innego brokera nie mają liczby',
  'The row has no total': 'Wiersz nie ma kwoty',
  "The fund's name is empty": 'Brakuje nazwy funduszu',
  'The unit price or number of units is zero': 'Cena lub liczba jednostek wynosi zero',
  "{} isn't a date": '{} nie jest datą',
  "{} isn't a number": '{} nie jest liczbą',
  '{} is empty': '{} jest puste',
  "This row couldn't be saved": 'Nie udało się zapisać tego wiersza',
  'This file has no {} sheet': 'W tym pliku nie ma arkusza {}',
  "This file isn't a valid Excel file": 'To nie jest prawidłowy plik Excel',
  "This file isn't a valid CSV": 'To nie jest prawidłowy plik CSV',
  "This doesn't look like an activity statement from Interactive Brokers. Download it as CSV and in English":
    'To nie wygląda na wyciąg z aktywności (Activity Statement) z Interactive Brokers. Pobierz go w CSV i po angielsku',
  "This doesn't look like the account statement of Revolut's investments":
    'To nie wygląda na wyciąg z konta inwestycyjnego w Revolucie',
  "This doesn't look like an account statement from DEGIRO": 'To nie wygląda na wyciąg z rachunku w DEGIRO',
  "This doesn't look like a file with trades or money operations from BOSSA":
    'To nie wygląda na plik z transakcjami ani z operacjami finansowymi z BOSSA',
  "This doesn't look like a report of transactions from PKO's brokerage house":
    'To nie wygląda na raport transakcji z biura maklerskiego PKO',
  "This doesn't look like a history of transactions or money from ING's brokerage house":
    'To nie wygląda na historię transakcji ani historię finansową z biura maklerskiego ING',
  'The trades are in the other file': 'Transakcje są w drugim pliku',
  'The exchange cancelled this trade': 'Giełda unieważniła tę transakcję',
  "Shares bought in a public offering can't be read yet, so they're missing here":
    'Akcji kupionych w ofercie publicznej jeszcze nie da się odczytać, więc ich tu brakuje',
  "Shares that were bought back can't be read yet, so they still count as held":
    'Wykupionych akcji jeszcze nie da się odczytać, więc nadal liczą się jako posiadane',
  "This is DEGIRO's list of transactions. Import the account statement (Account.csv) instead, which has the trades and the money too":
    'To lista transakcji z DEGIRO. Zaimportuj zamiast niej wyciąg z rachunku (Account.csv), który ma i transakcje, i pieniądze',
  'A change the company made to its shares, such as a split or a merger. TrackIt gets splits with the prices, and the others aren\'t supported yet':
    'Zmiana, której dokonała spółka, na przykład split albo fuzja. Splity TrackOwn bierze razem z cenami, a reszta nie jest jeszcze obsługiwana',
  'It was taken back later, or takes something back, so together they change nothing':
    'Zostało później cofnięte albo samo coś cofa, więc razem nic nie zmieniają',
  'No money moved, so it changes nothing': 'Nie ruszyły się żadne pieniądze, więc nic to nie zmienia',
  "The quantity and price don't give the amount": 'Liczba i cena nie dają kwoty transakcji',
  'The row has no currency': 'Wiersz nie ma waluty',
  "An amount isn't a number": 'Kwota nie jest liczbą',
  "This doesn't look like a Trading 212 export: it has no {} and {} columns":
    'To nie wygląda na eksport z Trading 212: brakuje kolumn {} i {}',
  "Files from this broker aren't supported yet": 'Pliki od tego brokera nie są jeszcze obsługiwane',
  "Money set aside for an order isn't a transaction": 'Środki zablokowane pod zlecenie to nie transakcja',
  "This kind of operation isn't supported yet": 'Ten rodzaj operacji nie jest jeszcze obsługiwany',
  'The row has too few columns': 'Wiersz ma za mało kolumn',
  'The trade has no name': 'Transakcja nie ma nazwy papieru',
  'The trade is neither a buy nor a sale': 'Transakcja nie jest ani kupnem, ani sprzedażą',
  'The commission is in another currency than the value': 'Prowizja jest w innej walucie niż wartość',
  "The time isn't a date": 'Czas transakcji nie jest datą',
  "This row couldn't be read": 'Nie udało się odczytać tego wiersza',
  'This is the order history, which has no prices for market orders. Import the transaction history and the financial history instead':
    'To historia zleceń, w której zlecenia PKC nie mają ceny. Zaimportuj zamiast niej historię transakcji i historię finansową',
  "This doesn't look like a transaction or financial history from eMakler":
    'To nie wygląda na historię transakcji ani historię finansową z eMaklera',
  'File is empty': 'Plik jest pusty',
  'Log in first': 'Najpierw się zaloguj',
  'Log in again': 'Zaloguj się ponownie',
  "Logging in isn't possible right now. Try again in a moment.": 'Logowanie jest teraz niemożliwe. Spróbuj ponownie za chwilę.',
  'Something went wrong on our side': 'Coś poszło nie tak po naszej stronie',
  "The import was interrupted. Import the file again, rows that were already saved won't be doubled.":
    'Import został przerwany. Zaimportuj plik jeszcze raz, zapisane już wiersze się nie powtórzą.',
  'An import is already in progress for this account': 'Na tym koncie trwa już inny import',
  'This account is closed. Reopen it to import into it.':
    'To konto jest zamknięte. Otwórz je ponownie, żeby do niego importować.',
  'An account needs a name': 'Konto musi mieć nazwę',
  'An import is still running on this account. Wait for it or stop it first.':
    'Na tym koncie trwa jeszcze import. Poczekaj na niego albo go zatrzymaj.',
  'An import is still running. Wait for it or stop it first.': 'Trwa jeszcze import. Poczekaj na niego albo go zatrzymaj.',
  "Your data can't be collected right now. Try again in a moment.": 'Nie można teraz zebrać Twoich danych. Spróbuj ponownie za chwilę.',
  'Not everything could be deleted. Try again in a moment.': 'Nie udało się usunąć wszystkiego. Spróbuj ponownie za chwilę.',
  "Your data is deleted, but your login isn't yet. Try again in a moment.":
    'Twoje dane są usunięte, ale logowanie jeszcze nie. Spróbuj ponownie za chwilę.',
  'Only money you spent can be paid back': 'Oddać można tylko część tego, co wydano',
  'Only money you received can pay something back': 'Zwrotem mogą być tylko otrzymane pieniądze',
  'None of your transactions has this account number': 'Żadna z Twoich transakcji nie ma tego numeru konta',
  'This import is already cancelled': 'Ten import został już cofnięty',
  'The file is empty': 'Plik jest pusty',
  "The file can't be read as CSV": 'Tego pliku nie da się odczytać jako CSV',
  "TrackIt doesn't recognise this file. It reads the CSV history from Erste, mBank, PKO, ING, Millennium, Pekao, Alior and Revolut.":
    'TrackOwn nie rozpoznaje tego pliku. Czyta historię w CSV z Erste, mBanku, PKO, ING, Millennium, Pekao, Aliora i Revoluta.',
  'The file has no transactions': 'W pliku nie ma transakcji',
  "None of the file's rows could be read": 'Nie udało się odczytać żadnego wiersza pliku',
  "TrackIt doesn't know this payment's state": 'TrackOwn nie zna stanu tej płatności',
  "This file doesn't fit the chosen account": 'Ten plik nie pasuje do wybranego konta',
  "Connecting a bank isn't open to everyone yet": 'Łączenie z bankiem nie jest jeszcze dostępne dla wszystkich',
  "This row doesn't have the 9 columns of an Erste statement": 'Ten wiersz nie ma 9 kolumn wyciągu z Erste',
  "A date or an amount in this row can't be read": 'Nie da się odczytać daty lub kwoty w tym wierszu',
  "Its balance doesn't follow from the other rows, so a transaction may be missing or misread":
    'Saldo nie wynika z pozostałych wierszy, więc może brakować transakcji albo jest źle odczytana',
  'This file is for an account in another currency than the one with its number':
    'Ten plik jest dla konta w innej walucie niż konto o tym numerze',
  "Connecting a bank isn't set up on this server": 'Łączenie z bankiem nie jest skonfigurowane na tym serwerze',
  "TrackIt can't connect to this bank": 'TrackOwn nie może połączyć się z tym bankiem',
  "This answer from the bank doesn't belong to a connection you started":
    'Ta odpowiedź banku nie należy do połączenia, które rozpoczęto',
  'This answer from the bank was already used': 'Ta odpowiedź banku została już użyta',
  'Connecting took too long. Start again.': 'Łączenie trwało zbyt długo. Zacznij od nowa.',
  "The bank didn't give access, so nothing was connected": 'Bank nie udzielił dostępu, więc nic nie zostało połączone',
  "The bank didn't share any accounts, so nothing was connected. Each account has to be linked at Enable Banking first.":
    'Bank nie udostępnił żadnego konta, więc nic nie zostało połączone. Każde konto trzeba najpierw powiązać w Enable Banking.',
  'This connection has ended. Connect the bank again.': 'To połączenie wygasło. Połącz bank ponownie.',
  "The bank's consent has ended. Connect the bank again.": 'Zgoda udzielona bankowi wygasła. Połącz bank ponownie.',
  'The bank allows only a few updates a day. Try again later.':
    'Bank pozwala tylko na kilka aktualizacji dziennie. Spróbuj później.',
  "The bank's answer can't be used anymore. Connect the bank again.":
    'Odpowiedzi banku nie można już użyć. Połącz bank ponownie.',
  "The bank didn't answer properly. Try again later.": 'Bank nie odpowiedział poprawnie. Spróbuj później.',
  'Enable Banking refused the request. Try again later.': 'Enable Banking odrzucił żądanie. Spróbuj później.',
  "Enable Banking can't be reached. Try again later.": 'Nie można połączyć się z Enable Banking. Spróbuj później.',
  "This connection can't be read anymore. Connect the bank again.":
    'Tego połączenia nie da się już odczytać. Połącz bank ponownie.',
}

const missingTable = "Couldn't find a table with the columns "

// 'Like this', but not the apostrophe in "isn't"
const quoted = /(?<!\w)'([^']*)'(?!\w)/g

export const backendText = (sentence: string, language: string): string => {
  // The services still call the app by its first name
  const english = sentence.replaceAll(quoted, '“$1”').replaceAll('TrackIt', 'TrackOwn')
  if (language !== 'pl') return english
  if (sentence.startsWith(missingTable)) return `Brakuje tabeli z kolumnami ${sentence.slice(missingTable.length)}`

  const parts = [...sentence.matchAll(quoted)].map(([, text]) => text)
  const translation = polish[sentence.replaceAll(quoted, '{}')]
  return translation?.replaceAll('{}', () => `„${parts.shift()}”`) ?? english
}
