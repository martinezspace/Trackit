package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.TransactionDirection;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

//Guesses for common Polish shops and payees, used when none of the user's own rules fits.
//Banks rarely give a category, and Erste's statements have none. The first that fits wins, so the order matters:
//"Uber Eats" is eating out before "Uber" is transport.
final class StarterRules {

    private record Guess(SystemCategory category, TransactionDirection direction, Pattern words) {}

    //How Polish banks describe moving money between the same person's accounts, and changing currency between them
    private static final String OWN_WORDS = "mi[ęe]dzy twoimi kontami|mi[ęe]dzy (swoimi|w[łl]asnymi) rachunkami"
            + "|przelew w[łl]asny|transakcja efx|wymiana walut\\w*|przewalutowanie [śs]rodk[óo]w"
            //Revolut's
            + "|exchanged to \\w+|top-up by";

    //How they describe a transfer to a phone number, which goes to a person
    private static final String TO_A_PERSON = "przelew\\w*( blik)? na (numer )?telefon\\w*|blik na telefon|blik p2p";

    //Names of shops come first, then words that say what a shop sells, which also fit those nobody has heard of.
    //The more a word can mean, the later it is: "sklep" is last, because a shop called just that mostly sells food.
    private static final List<Guess> GUESSES = List.of(
            outbound(SystemCategory.OWN_TRANSFER, OWN_WORDS),
            inbound(SystemCategory.OWN_TRANSFER, OWN_WORDS),
            //Paying off one's own card, and topping up an account at a bank that works like one
            outbound(SystemCategory.OWN_TRANSFER, "sp[łl]ata (karty|zad[łl]u[żz]enia|nale[żz]no[śs]ci)( kredytowej)?|revolut|zen\\.com"),
            inbound(SystemCategory.OWN_TRANSFER, "sp[łl]ata (karty|zad[łl]u[żz]enia|nale[żz]no[śs]ci)( kredytowej)?|revolut"),
            outbound(SystemCategory.INVESTING, "xtb|x-trade|trading ?212|dom maklerski|emakler|bossa|obligacj\\w*|ppk|ikz?e"
                    + "|degiro|interactive brokers|etoro|saxo|freedom24|finax|binance|zonda|kraken|coinbase"),
            inbound(SystemCategory.INVESTING, "xtb|x-trade|trading ?212|dom maklerski|emakler|bossa|obligacj\\w*"
                    + "|degiro|interactive brokers|etoro|saxo|freedom24|finax|binance|zonda|kraken|coinbase"),
            outbound(SystemCategory.CASH, "bankomat\\w*|atm|cash withdrawal|wyp[łl]ata got[óo]wki"),
            outbound(SystemCategory.TAXES, "zus|urz[ąa]d skarbowy|podatek\\w*|mikrorachun\\w*"),
            outbound(SystemCategory.FEES, "op[łl]ata za|prowizja|prowizji"),

            outbound(SystemCategory.EATING_OUT, "uber ?eats|pyszne|glovo|wolt|bolt ?food|mcdonald'?s?|kfc|burger ?king|bk"
                    + "|subway|pizz\\w*|restaur\\w*|bistro|kebab|sushi|starbucks|costa coffee|kawiarni\\w*|cafe|caffe"
                    + "|bar mleczny|north fish|telepizza|domino'?s|da grasso|popeyes|max premium burgers|pasibus|zahir"
                    + "|green caffe nero|so! coffee|salad story|berlin doner|sphinx|sfinks"),
            outbound(SystemCategory.GROCERIES, "biedronka|lidl|kaufland|carrefour|auchan|[żz]abka|netto|aldi|dino"
                    + "|stokrotka|lewiatan|intermarch[eé]|polomarket|freshmarket|spo[łl]em|delikatesy|frisco"
                    + "|piotr i pawe[łl]|selgros|makro|top market|groszek|lisek|chata polska|odido|euro sklep"
                    + "|e\\.?leclerc|leclerc|barbora|twój market|arhelan|topaz|inmedio|relay"),
            outbound(SystemCategory.SUBSCRIPTIONS, "netflix|spotify|hbo|max\\.com|disney\\+?|youtube|google play"
                    + "|apple\\.com|icloud|itunes|amazon prime|prime video|canal\\+|player\\.pl|tidal|audible"
                    + "|storytel|legimi|chatgpt|openai|microsoft|adobe|patreon|anthropic|claude(\\.ai)?|cursor|github"
                    + "|google one|notion|figma|canva|dropbox|midjourney|perplexity|nordvpn|surfshark|proton|skyshowtime"
                    + "|crunchyroll|viaplay|deezer|duolingo|linkedin|subscription|subskrypcj\\w*|abonament"),
            //Before the petrol station of the same name
            outbound(SystemCategory.SHOPPING, "orlen paczka|inpost|paczkomat\\w*|poczta polska|dpd|dhl"),
            outbound(SystemCategory.TRANSPORT, "orlen|bp|shell|circle ?k|lotos|moya|amic|stacja paliw|uber|bolt"
                    + "|free ?now|itaxi|taxi|jakdojade|pkp|intercity|koleje|polregio|mpk|ztm|zkm|skycash|mobilet"
                    + "|parking\\w*|autostrad\\w*|flixbus|traficar|panek|veturilo|nextbike|myjnia|e-?toll|avia"
                    + "|skm|wkd|arriva|koleo|bilkom|mevo|lime|dott|autopay mobility|mobiparking|wulkaniz\\w*"
                    + "|mechanik\\w*|stacja kontroli"),
            outbound(SystemCategory.HOUSING, "czynsz\\w*|wsp[óo]lnot\\w*|sp[óo][łl]dzielni\\w*|najem|najmu|wynajem"),
            outbound(SystemCategory.BILLS, "pge|tauron|enea|energa|innogy|e\\.on|pgnig|fortum|veolia|wodoci[ąa]g\\w*"
                    + "|mpwik|aquanet|orange|play|plus|t-mobile|polkomtel|netia|upc|vectra|inea|nju|heyah"
                    + "|ubezpiecz\\w*|pzu|warta|allianz|ergo hestia|generali|link4"),
            outbound(SystemCategory.ENTERTAINMENT, "cinema city|multikino|helios|kino|teatr\\w*|ebilet|eventim|steam"
                    + "|playstation|xbox|nintendo|epic games|steamgames(\\.com)?|riot( games)?|blizzard|battle\\.net"
                    + "|supercell|roblox|twitch|gog(\\.com)?|g2a(\\.com)?|eneba|kinguin|playerauctions|paymentwall|stillfront"
                    + "|muzeum|filharmoni\\w*|kr[ęe]gielni\\w*|bowling|escape room|zoo|aquapark\\w*|p[łl]ywalni\\w*"
                    + "|going\\.|biletomat|kupbilecik|ticketmaster|klub|pub|disco\\w*"),
            outbound(SystemCategory.TRAVEL, "booking\\.com|airbnb|hotel\\w*|hostel\\w*|ryanair|wizz ?air|lufthansa"
                    + "|easyjet|lot polish|expedia|agoda|trip\\.com|esky|norwegian|klm|itaka|tui|rainbow tours|coral travel"
                    + "|pensjonat|nocleg\\w*|camping|apartament\\w*"),
            outbound(SystemCategory.HEALTH, "aptek\\w*|doz|super-pharm|medicover|lux ?med|enel-?med|dentyst\\w*"
                    + "|stomatolog\\w*|przychodni\\w*|szpital\\w*|optyk|vision express|diagnostyka|synevo|alab|polmed"
                    + "|medyczn\\w*|klinik\\w*|ortodon\\w*|fizjoterap\\w*|rehabilitac\\w*|psycholog\\w*|psychoterap\\w*"
                    + "|okulist\\w*|fryzjer\\w*|barber\\w*|kosmetyczn\\w*|si[łl]owni\\w*|fitness|multisport|zdrofit"),
            outbound(SystemCategory.SHOPPING, "allegro|amazon|zalando|ikea|decathlon|rossmann|hebe|empik|media ?markt"
                    + "|rtv euro agd|euro ?agd|x-kom|morele|komputronik|castorama|leroy merlin|obi|pepco|action"
                    + "|sinsay|reserved|h&m|hm|zara|ccc|deichmann|temu|aliexpress|shein|vinted|smyk|jysk|tk maxx"
                    + "|douglas|sephora|notino|media ?expert|answear|eobuwie|modivo|cropp|mohito|olx|ebay|bershka"
                    + "|stradivarius|pull ?& ?bear|massimo dutti|mango|nike|adidas|sizeer|snipes|half ?price|kik|peek"
                    + "|cloppenburg|vistula|w[óo]lczanka|home ?& ?you|duka|flying tiger|dealz|bricomarche|bricoman"
                    + "|jubiler\\w*|kwiaciarni\\w*|ksi[ęe]garni\\w*|drogeri\\w*|odzie[żz]\\w*|obuwi\\w*|obuwnicz\\w*"
                    + "|meblow\\w*|meble|zoologiczn\\w*|papiernicz\\w*|sportow\\w*|sklep internetowy|vape\\w*"),

            //What a place is called when only the people nearby know it
            outbound(SystemCategory.EATING_OUT, "kebap\\w*|burger\\w*|ramen|wok|grill|tawern\\w*|karczm\\w*|gospod[ay]"
                    + "|go[śs]cini?ec|zajazd|pierogarni\\w*|nale[śs]nik\\w*|trattoria|osteria|lodziarni\\w*|lody"
                    + "|cukierni\\w*|p[ąa]czk\\w*|coffee|kawa|bar|browar\\w*|gastro\\w*|catering|food|obiady|jad[łl]odajni\\w*"),
            outbound(SystemCategory.GROCERIES, "piekarni\\w*|spo[żz]ywcz\\w*|warzyw\\w*|mi[ęe]sn\\w*|w[ęe]dlin\\w*"
                    + "|rybn\\w*|super ?market|market|abc|kiosk|sklep\\w*"),

            inbound(SystemCategory.SALARY, "wynagrodz\\w*|pensj\\w*|premi[ai]|salary|payroll"),
            inbound(SystemCategory.INTEREST, "odsetki|kapitalizacj\\w*|interest"),
            inbound(SystemCategory.REFUNDS, "zwrot\\w*|refund\\w*|reklamacj\\w*|chargeback|cashback|moneyback"),
            inbound(SystemCategory.OTHER_INCOME, "wp[łl]ata we wp[łl]atomacie|wp[łl]ata got[óo]wki|wp[łl]ata w[łl]asna"
                    + "|stypendi\\w*|zasi[łl]\\w*|[śs]wiadczeni\\w*|emerytur\\w*|800 ?\\+"),

            //Last, because a title such as "for pizza" says what the money was for
            outbound(SystemCategory.FAMILY_FRIENDS, TO_A_PERSON),
            inbound(SystemCategory.FAMILY_FRIENDS, TO_A_PERSON));

    private StarterRules() {
    }

    static Optional<SystemCategory> guess(TransactionDirection direction, String merchant, String description) {
        String text = ((merchant == null ? "" : merchant) + " " + (description == null ? "" : description))
                .toLowerCase(Locale.ROOT);
        if (text.isBlank()) return Optional.empty();
        if (DepositWords.opens(direction, text) || DepositWords.returns(direction, text)) {
            return Optional.of(SystemCategory.OWN_TRANSFER);
        }
        return GUESSES.stream()
                .filter(guess -> guess.direction() == direction && guess.words().matcher(text).find())
                .map(Guess::category)
                .findFirst();
    }

    private static Guess outbound(SystemCategory category, String words) {
        return new Guess(category, TransactionDirection.OUTBOUND, whole(words));
    }

    private static Guess inbound(SystemCategory category, String words) {
        return new Guess(category, TransactionDirection.INBOUND, whole(words));
    }

    //Whole words only, so that "bp" isn't found inside another word
    private static Pattern whole(String words) {
        return Pattern.compile("(?<![\\p{L}\\d])(?:" + words + ")(?![\\p{L}\\d])", Pattern.UNICODE_CHARACTER_CLASS);
    }
}
