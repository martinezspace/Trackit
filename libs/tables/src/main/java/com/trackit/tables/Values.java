package com.trackit.tables;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads dates, numbers and currencies the ways banks and brokers write them. */
public final class Values {

    private static final Pattern TIME = Pattern.compile("(?<!\\d)(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?:[.,]\\d+)?\\s*([AaPp][Mm])?");
    private static final Pattern COMPACT = Pattern.compile("(\\d{4})(\\d{2})(\\d{2})");
    //The first three letters are enough, in English and in Polish
    private static final List<List<String>> MONTHS = List.of(
            List.of("jan", "sty"), List.of("feb", "lut"), List.of("mar"), List.of("apr", "kwi"), List.of("may", "maj"),
            List.of("jun", "cze"), List.of("jul", "lip"), List.of("aug", "sie"), List.of("sep", "wrz"),
            List.of("oct", "paz"), List.of("nov", "lis"), List.of("dec", "gru"));

    //A currency or a unit may stand on either side
    private static final Pattern UNITS = Pattern.compile("^[\\p{L}\\p{Sc}]{1,4}\\.?|[\\p{L}\\p{Sc}]{1,4}\\.?$");
    private static final Map<DecimalMark, Pattern> NUMBER = Map.of(
            DecimalMark.POINT, Pattern.compile("(\\d{1,3}(,\\d{3})+|\\d+)(\\.\\d*)?|\\.\\d+"),
            DecimalMark.COMMA, Pattern.compile("(\\d{1,3}(\\.\\d{3})+|\\d+)(,\\d*)?|,\\d+"));
    private static final Pattern CODE = Pattern.compile("(?<!\\p{L})[A-Z]{3}(?!\\p{L})");
    private static final Map<String, String> SIGNS = Map.of("zł", "PLN", "€", "EUR", "$", "USD", "£", "GBP");

    private Values() {
    }

    /** Null when the cell is empty. The time is midnight when there's none, see {@link #hasTime}. */
    public static LocalDateTime dateTime(Cell cell, DateOrder order) {
        if (cell.time() != null) return cell.time();
        if (cell.isEmpty()) return null;
        String text = cell.text();
        Matcher time = TIME.matcher(text);
        LocalTime at = LocalTime.MIDNIGHT;
        try {
            if (time.find()) {
                at = timeOf(time);
                text = text.substring(0, time.start());
            }
            return day(text, order).atTime(at);
        } catch (DateTimeException | NumberFormatException e) {
            throw new UnreadableValueException();
        }
    }

    public static boolean hasTime(Cell cell) {
        return cell.time() != null ? !cell.time().toLocalTime().equals(LocalTime.MIDNIGHT) : TIME.matcher(cell.text()).find();
    }

    /** For a column that only has the time. Null when the cell is empty. */
    public static LocalTime time(Cell cell) {
        if (cell.time() != null) return cell.time().toLocalTime();
        if (cell.isEmpty()) return null;
        Matcher time = TIME.matcher(cell.text());
        try {
            if (time.find()) return timeOf(time);
        } catch (DateTimeException e) {
            //Said below
        }
        throw new UnreadableValueException();
    }

    /** Null when the cell is empty. "(12.50)" and "12.50-" are below zero. */
    public static BigDecimal number(Cell cell, DecimalMark mark) {
        if (cell.number() != null) return cell.number();
        if (cell.isEmpty()) return null;
        String text = cell.text().replaceAll("[\\s\\u00a0\\u202f\\u2009'’]", "").replace('\u2212', '-').replace('\u2013', '-');
        boolean below = false;
        //What's around the digits, in whichever order it comes
        for (int i = 0; i < 4; i++) {
            if (text.startsWith("(") && text.endsWith(")") && text.length() > 1) {
                below = true;
                text = text.substring(1, text.length() - 1);
            }
            if (text.startsWith("-") || text.endsWith("-")) {
                below = true;
                text = text.startsWith("-") ? text.substring(1) : text.substring(0, text.length() - 1);
            }
            if (text.startsWith("+")) text = text.substring(1);
            text = UNITS.matcher(text).replaceFirst("");
        }
        if (!NUMBER.get(mark).matcher(text).matches()) throw new UnreadableValueException();
        String plain = mark == DecimalMark.COMMA ? text.replace(".", "").replace(',', '.') : text.replace(",", "");
        BigDecimal value = new BigDecimal(plain);
        return below ? value.negate() : value;
    }

    /** "PLN", also from "12,50 zł". Null when the cell names none. */
    public static String currency(Cell cell) {
        String text = cell.text();
        for (Map.Entry<String, String> sign : SIGNS.entrySet()) {
            if (text.toLowerCase(Locale.ROOT).contains(sign.getKey())) return sign.getValue();
        }
        //London's pence, which the caller turns into pounds
        if (text.contains("GBp") || text.contains("GBx")) return "GBX";
        Matcher code = CODE.matcher(text.length() == 3 ? text.toUpperCase(Locale.ROOT) : text);
        return code.find() ? code.group() : null;
    }

    static boolean isDate(Cell cell) {
        if (cell.time() != null) return true;
        return !cell.isEmpty() && Arrays.stream(DateOrder.values()).anyMatch(order -> isDate(cell, order));
    }

    static boolean isDate(Cell cell, DateOrder order) {
        try {
            return dateTime(cell, order) != null;
        } catch (UnreadableValueException e) {
            return false;
        }
    }

    static boolean isNumber(Cell cell) {
        return Arrays.stream(DecimalMark.values()).anyMatch(mark -> isNumber(cell, mark));
    }

    static boolean isNumber(Cell cell, DecimalMark mark) {
        try {
            return number(cell, mark) != null;
        } catch (UnreadableValueException e) {
            return false;
        }
    }

    private static LocalTime timeOf(Matcher time) {
        int hour = Integer.parseInt(time.group(1));
        String half = time.group(4);
        if (half != null) hour = hour % 12 + (half.equalsIgnoreCase("pm") ? 12 : 0);
        return LocalTime.of(hour, Integer.parseInt(time.group(2)), time.group(3) == null ? 0 : Integer.parseInt(time.group(3)));
    }

    private static LocalDate day(String text, DateOrder order) {
        Matcher compact = COMPACT.matcher(text.strip());
        if (compact.matches()) return date(compact.group(1), compact.group(2), compact.group(3));

        //The T of "2026-01-31T10:00" isn't a part of the day
        List<String> parts = Arrays.stream(text.replaceFirst("(?<=\\d)T\\s*$", "").split("[^\\p{L}\\d]+"))
                .filter(part -> !part.isEmpty()).toList();
        if (parts.size() != 3) throw new UnreadableValueException();

        String first = parts.get(0);
        String second = parts.get(1);
        String third = parts.get(2);
        if (month(second) != null) {
            return first.length() == 4 ? date(first, month(second), third) : date(third, month(second), first);
        }
        if (month(first) != null) return date(third, month(first), second);
        if (first.length() == 4 || order == DateOrder.YEAR_FIRST) return date(first, second, third);
        return order == DateOrder.MONTH_FIRST ? date(third, first, second) : date(third, second, first);
    }

    private static String month(String text) {
        String plain = Words.plain(text);
        if (plain.length() < 3 || !Character.isLetter(plain.charAt(0))) return null;
        for (int i = 0; i < MONTHS.size(); i++) {
            if (MONTHS.get(i).contains(plain.substring(0, 3))) return String.valueOf(i + 1);
        }
        return null;
    }

    private static LocalDate date(String year, String month, String day) {
        if (month.length() > 2 || day.length() > 2 || year.length() != 2 && year.length() != 4) throw new UnreadableValueException();
        int whole = Integer.parseInt(year) + (year.length() == 2 ? 2000 : 0);
        //So that a number such as 1.234 can't pass for one
        if (whole < 1950 || whole > 2100) throw new UnreadableValueException();
        return LocalDate.of(whole, Integer.parseInt(month), Integer.parseInt(day));
    }
}
