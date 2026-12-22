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
            + "|przelew w[łl]asny|transakcja efx|wymiana walut\\w*|przewalutowanie [śs]rodk[óo]w";

    private static final List<Guess> GUESSES = List.of(
            outbound(SystemCategory.OWN_TRANSFER, OWN_WORDS),
            inbound(SystemCategory.OWN_TRANSFER, OWN_WORDS),
            outbound(SystemCategory.INVESTING, "xtb|x-trade|trading ?212|dom maklerski|emakler|bossa|obligacj\\w*|ppk|ikze?"),
            inbound(SystemCategory.INVESTING, "xtb|x-trade|trading ?212|dom maklerski|emakler|bossa|obligacj\\w*"),
            outbound(SystemCategory.CASH, "bankomat\\w*|atm|wyp[łl]ata got[óo]wki"),
            outbound(SystemCategory.TAXES, "zus|urz[ąa]d skarbowy|podatek\\w*|mikrorachun\\w*"),
            outbound(SystemCategory.FEES, "op[łl]ata za|prowizja|prowizji"),
            outbound(SystemCategory.EATING_OUT, "uber ?eats|pyszne|glovo|wolt|bolt ?food|mcdonald'?s?|kfc|burger ?king"
                    + "|subway|pizz\\w*|restaur\\w*|bistro|kebab|sushi|starbucks|costa coffee|kawiarni\\w*|cafe|caffe"
                    + "|bar mleczny|north fish|telepizza|domino'?s|da grasso"),
            outbound(SystemCategory.GROCERIES, "biedronka|lidl|kaufland|carrefour|auchan|[żz]abka|netto|aldi|dino"
                    + "|stokrotka|lewiatan|intermarch[eé]|polomarket|freshmarket|spo[łl]em|delikatesy|frisco"
                    + "|piotr i pawe[łl]|selgros|makro|top market|groszek|lisek"),
            outbound(SystemCategory.SUBSCRIPTIONS, "netflix|spotify|hbo|max\\.com|disney\\+?|youtube|google play"
                    + "|apple\\.com|icloud|itunes|amazon prime|prime video|canal\\+|player\\.pl|tidal|audible"
                    + "|storytel|legimi|chatgpt|openai|microsoft|adobe|patreon"),
            outbound(SystemCategory.TRANSPORT, "orlen|bp|shell|circle ?k|lotos|moya|amic|stacja paliw|uber|bolt"
                    + "|free ?now|itaxi|taxi|jakdojade|pkp|intercity|koleje|polregio|mpk|ztm|zkm|skycash|mobilet"
                    + "|parking\\w*|autostrad\\w*|flixbus|traficar|panek|veturilo|nextbike|myjnia|e-?toll"),
            outbound(SystemCategory.HOUSING, "czynsz\\w*|wsp[óo]lnot\\w*|sp[óo][łl]dzielni\\w*|najem|najmu"),
            outbound(SystemCategory.BILLS, "pge|tauron|enea|energa|innogy|e\\.on|pgnig|fortum|veolia|wodoci[ąa]g\\w*"
                    + "|mpwik|aquanet|orange|play|plus|t-mobile|polkomtel|netia|upc|vectra|inea|nju|heyah"
                    + "|ubezpiecz\\w*|pzu|warta|allianz|ergo hestia|generali|link4"),
            outbound(SystemCategory.ENTERTAINMENT, "cinema city|multikino|helios|kino|teatr\\w*|ebilet|eventim|steam"
                    + "|playstation|xbox|nintendo|epic games"),
            outbound(SystemCategory.TRAVEL, "booking\\.com|airbnb|hotel\\w*|hostel\\w*|ryanair|wizz ?air|lufthansa"
                    + "|easyjet|lot polish|expedia"),
            outbound(SystemCategory.HEALTH, "aptek\\w*|doz|super-pharm|medicover|lux ?med|enel-?med|dentyst\\w*"
                    + "|stomatolog\\w*|przychodni\\w*|szpital\\w*|optyk|vision express|diagnostyka|synevo|alab"),
            outbound(SystemCategory.SHOPPING, "allegro|amazon|zalando|ikea|decathlon|rossmann|hebe|empik|media ?markt"
                    + "|rtv euro agd|euro ?agd|x-kom|morele|komputronik|castorama|leroy merlin|obi|pepco|action"
                    + "|sinsay|reserved|h&m|zara|ccc|deichmann|temu|aliexpress|shein|vinted|smyk|jysk|tk maxx"
                    + "|douglas|sephora|notino|media ?expert|answear|eobuwie|modivo|cropp|mohito"),
            inbound(SystemCategory.SALARY, "wynagrodz\\w*|pensj\\w*|premi[ai]|salary|payroll"),
            inbound(SystemCategory.INTEREST, "odsetki|kapitalizacj\\w*|interest"),
            inbound(SystemCategory.REFUNDS, "zwrot\\w*|refund\\w*|reklamacj\\w*|chargeback"));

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
