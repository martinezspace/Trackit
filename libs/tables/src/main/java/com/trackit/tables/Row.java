package com.trackit.tables;

import java.util.List;

/** @param number the one a spreadsheet shows, from 1 */
public record Row(int number, List<Cell> cells) {

    /** Empty when the row is shorter than that. */
    public Cell cell(int column) {
        return column < 0 || column >= cells.size() ? Cell.EMPTY : cells.get(column);
    }

    boolean isEmpty() {
        return cells.stream().allMatch(Cell::isEmpty);
    }

    int filled() {
        return (int) cells.stream().filter(cell -> !cell.isEmpty()).count();
    }
}
