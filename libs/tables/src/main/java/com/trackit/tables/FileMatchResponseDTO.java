package com.trackit.tables;

import jakarta.annotation.Nullable;

import java.util.List;

/**
 * A file as the user sees it while matching its columns: what's in it, and what TrackIt takes each part for.
 *
 * @param sheets      names of an Excel file's sheets, one empty name for a CSV
 * @param topRows     the first rows, to point at the one with the names of the columns
 * @param headerRow   0 when no row has them
 * @param words       the different words in the column with the kind of row, the most common first
 * @param missing     what still has to be matched. Until then nothing is read.
 * @param remembered  whether it was matched this way before
 */
public record FileMatchResponseDTO(List<String> sheets, int sheet, List<FileRowResponseDTO> topRows, int headerRow,
                                   List<FileColumnResponseDTO> columns, List<FileWordResponseDTO> words, DateOrder dateOrder,
                                   DecimalMark decimalMark, List<String> missing, boolean remembered) {

    public record FileRowResponseDTO(int number, List<String> cells) {
    }

    /** @param field null when the column isn't used */
    public record FileColumnResponseDTO(int index, @Nullable String name, List<String> examples, @Nullable String field) {
    }

    /** @param meaning null when the user has to say */
    public record FileWordResponseDTO(String word, int count, @Nullable String meaning) {
    }
}
