// The backend explains problems in English. These are the Polish versions, with {} standing for a part in quotes.
// A sentence that's missing here is shown in English.
const polish: Record<string, string> = {
  "Corrections aren't supported yet": 'Korekty nie są jeszcze obsługiwane',
  "Moving shares to another broker isn't supported yet": 'Przenoszenie akcji do innego brokera nie jest jeszcze obsługiwane',
  "Moves inside the same account don't change it": 'Przesunięcia w ramach jednego konta niczego nie zmieniają',
  "The total isn't a transaction": 'Wiersz z sumą to nie transakcja',
  "{} isn't supported yet": '{} nie jest jeszcze obsługiwane',
  "{} is a kind of row TrackIt doesn't know": '{} to rodzaj wiersza, którego TrackIt nie zna',
  "This is a kind of row TrackIt doesn't know": 'To rodzaj wiersza, którego TrackIt nie zna',
  'TrackIt holds a different number of these shares than the broker lists':
    'TrackIt ma inną liczbę tych akcji, niż podaje broker',
  'The broker lists shares that TrackIt has no record of': 'Broker podaje akcje, o których TrackIt nic nie wie',
  "These have different ISINs, so they aren't the same instrument":
    'Mają różne numery ISIN, więc to nie jest ten sam instrument',
  'Merge the other way round, so that the one with an ISIN stays':
    'Połącz je odwrotnie, żeby został ten z numerem ISIN',
  'The instrument that stays is missing a share split of the other one':
    'Instrument, który zostaje, nie zna podziału akcji tego drugiego',
  'The instrument that stays is already merged into another one':
    'Instrument, który zostaje, jest już połączony z innym',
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
  'Something went wrong on our side': 'Coś poszło nie tak po naszej stronie',
  "The import was interrupted. Import the file again, rows that were already saved won't be doubled.":
    'Import został przerwany. Zaimportuj plik jeszcze raz, zapisane już wiersze się nie powtórzą.',
  'An import is already in progress for this account': 'Na tym koncie trwa już inny import',
  'This account is closed. Reopen it to import into it.':
    'To konto jest zamknięte. Otwórz je ponownie, żeby do niego importować.',
  'An account needs a name': 'Konto musi mieć nazwę',
  'An import is still running on this account. Wait for it or stop it first.':
    'Na tym koncie trwa jeszcze import. Poczekaj na niego albo go zatrzymaj.',
  'This import is already cancelled': 'Ten import został już cofnięty',
}

const missingTable = "Couldn't find a table with the columns "

// 'Like this', but not the apostrophe in "isn't"
const quoted = /(?<!\w)'([^']*)'(?!\w)/g

export const backendText = (sentence: string, language: string): string => {
  const english = sentence.replaceAll(quoted, '“$1”')
  if (language !== 'pl') return english
  if (sentence.startsWith(missingTable)) return `Brakuje tabeli z kolumnami ${sentence.slice(missingTable.length)}`

  const parts = [...sentence.matchAll(quoted)].map(([, text]) => text)
  const translation = polish[sentence.replaceAll(quoted, '{}')]
  return translation?.replaceAll('{}', () => `„${parts.shift()}”`) ?? english
}
