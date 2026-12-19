package com.trackit.investmentservice.csv;

import org.apache.poi.ss.usermodel.Workbook;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

//Shares moved to XTB from another broker. No money moves then, so "Cash Operations" doesn't mention them.
//The other two sheets do, with the price that was paid at the earlier broker.
class XtbMovedShares {

    //Newer exports call it "Stocks/ETF purchase"
    private static final Set<String> PURCHASE = Set.of("stock purchase", "stocks/etf purchase");

    //What is left of a position, or what was sold of it at once
    private record Part(ExcelTable.TableRow row, boolean open) {

        BigDecimal quantity() {
            return row.requiredDecimal("Volume");
        }

        BigDecimal paid() {
            return open ? row.requiredDecimal("Value").subtract(row.requiredDecimal("Gross Profit"))
                    : row.requiredDecimal("Purchase Value");
        }

        BigDecimal openPrice() {
            return row.requiredDecimal(open ? "Open price" : "Open Price");
        }

        LocalDateTime openedAt() {
            return row.dateTime(open ? "Open time (UTC)" : "Open Time (UTC)");
        }
    }

    //Reading the numbers can fail, so it only happens when they are asked for
    record Position(String id, List<Part> parts) {

        int rowNumber() {
            return parts.getFirst().row().number();
        }

        String ticker() {
            return parts.getFirst().row().text("Ticker");
        }

        //The sheet with open positions has the ID where the name would be
        String instrument() {
            return parts.stream().filter(part -> !part.open()).map(part -> part.row().text("Instrument"))
                    .filter(name -> !name.isEmpty()).findFirst().orElse(ticker());
        }

        String category() {
            return parts.getFirst().row().text("Category");
        }

        BigDecimal quantity() {
            return parts.stream().map(Part::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal paid() {
            return parts.stream().map(Part::paid).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal openPrice() {
            return parts.getFirst().openPrice();
        }

        LocalDateTime openedAt() {
            return parts.getFirst().openedAt();
        }
    }

    static List<Position> find(Workbook workbook, ExcelTable operations) {
        Set<String> bought = new HashSet<>();
        LocalDateTime first = null;
        for (ExcelTable.TableRow row : operations.rows()) {
            if (PURCHASE.contains(row.text("Type").toLowerCase())) bought.add(row.text("Position ID"));
            LocalDateTime time = timeOf(row, "Time");
            if (time != null && (first == null || time.isBefore(first))) first = time;
        }
        if (first == null) return List.of();

        Map<String, List<Part>> positions = new LinkedHashMap<>();
        ExcelTable.findOptional(workbook.getSheet("Closed Positions"), "Ticker", "Type", "Volume", "Open Price",
                        "Open Time (UTC)", "Purchase Value", "Position ID")
                .ifPresent(table -> table.forEachRow(row -> add(positions, row.text("Position ID"), new Part(row, false))));
        ExcelTable.findOptional(workbook.getSheet("Open Positions"), "Instrument/Position", "Ticker", "Type", "Volume",
                        "Value", "Open price", "Open time (UTC)", "Gross Profit")
                .ifPresent(table -> table.forEachRow(
                        row -> add(positions, row.text("Instrument/Position"), new Part(row, true))));

        LocalDateTime start = first;
        return positions.entrySet().stream()
                .filter(position -> !bought.contains(position.getKey()))
                .map(position -> new Position(position.getKey(), position.getValue()))
                //An earlier one may have been bought before this file starts
                .filter(position -> {
                    Part part = position.parts().getFirst();
                    LocalDateTime opened = timeOf(part.row(), part.open() ? "Open time (UTC)" : "Open Time (UTC)");
                    return opened != null && !opened.isBefore(start);
                })
                .toList();
    }

    //The open ones are grouped, and a group's own row has a name instead of an ID
    private static void add(Map<String, List<Part>> positions, String id, Part part) {
        if (!id.matches("\\d+") || !part.row().text("Type").equals("BUY") || part.row().text("Ticker").isEmpty()) return;
        positions.computeIfAbsent(id, key -> new ArrayList<>()).add(part);
    }

    private static LocalDateTime timeOf(ExcelTable.TableRow row, String column) {
        try {
            return row.dateTime(column);
        } catch (RowException e) {
            return null;
        }
    }
}
