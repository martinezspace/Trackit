package com.trackit.tables;

import java.util.Map;

/**
 * What the user said a file's columns and words mean. It's saved, and used again for a file with the same column names.
 * In a request anything can be null, and is then guessed.
 *
 * @param sheet     which one of an Excel file, from 0
 * @param headerRow the row with the names of the columns, as a spreadsheet numbers it. 0 when there's none.
 * @param columns   what each column is, by its place from 0. One that isn't here isn't used.
 * @param words     what the words in the column with the kind of row mean
 */
public record ColumnMatch(Integer sheet, Integer headerRow, Map<Integer, String> columns, Map<String, String> words,
                          DateOrder dateOrder, DecimalMark decimalMark) {

    public static final ColumnMatch NOTHING = new ColumnMatch(null, null, null, null, null, null);
}
