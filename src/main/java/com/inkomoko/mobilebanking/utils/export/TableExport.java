package com.inkomoko.mobilebanking.utils.export;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/** Shared CSV / XLSX / PDF table downloads for admin reports. */
public final class TableExport {

    public enum Format {
        CSV, XLSX, PDF;

        public static Format of(String raw) {
            if (raw == null || raw.isBlank()) return CSV;
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "xlsx", "excel", "xls" -> XLSX;
                case "pdf" -> PDF;
                default -> CSV;
            };
        }

        String extension() {
            return switch (this) {
                case CSV -> "csv";
                case XLSX -> "xlsx";
                case PDF -> "pdf";
            };
        }

        MediaType mediaType() {
            return switch (this) {
                case CSV -> new MediaType("text", "csv", StandardCharsets.UTF_8);
                case XLSX -> MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                case PDF -> MediaType.APPLICATION_PDF;
            };
        }
    }

    public record Column(String key, String header) {
    }

    private TableExport() {
    }

    /** Keep only requested keys (comma-separated); unknown keys ignored; empty → all columns. */
    public static List<Column> select(List<Column> all, String columnsCsv) {
        if (all == null || all.isEmpty()) return List.of();
        if (columnsCsv == null || columnsCsv.isBlank()) return all;
        Set<String> wanted = new LinkedHashSet<>();
        for (String part : columnsCsv.split(",")) {
            String key = part.trim();
            if (!key.isEmpty()) wanted.add(key);
        }
        if (wanted.isEmpty()) return all;
        List<Column> picked = new ArrayList<>();
        for (Column c : all) {
            if (wanted.contains(c.key())) picked.add(c);
        }
        return picked.isEmpty() ? all : picked;
    }

    public static <T> List<List<String>> rows(List<Column> cols, List<T> items, Function<T, Function<String, String>> cell) {
        List<List<String>> out = new ArrayList<>(items.size());
        for (T item : items) {
            Function<String, String> getter = cell.apply(item);
            List<String> row = new ArrayList<>(cols.size());
            for (Column c : cols) {
                String v = getter.apply(c.key());
                row.add(v == null ? "" : v);
            }
            out.add(row);
        }
        return out;
    }

    public static ResponseEntity<byte[]> attachment(Format format, String basename, String title,
                                                    List<Column> columns, List<List<String>> dataRows) {
        try {
            byte[] body = switch (format) {
                case CSV -> csv(columns, dataRows);
                case XLSX -> xlsx(title, columns, dataRows);
                case PDF -> pdf(title, columns, dataRows);
            };
            String filename = basename + "." + format.extension();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .contentType(format.mediaType())
                    .body(body);
        } catch (Exception e) {
            throw new IllegalStateException("Export failed: " + e.getMessage(), e);
        }
    }

    public static byte[] csv(List<Column> columns, List<List<String>> dataRows) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escapeCsv(columns.get(i).header()));
        }
        sb.append('\n');
        for (List<String> row : dataRows) {
            for (int i = 0; i < columns.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(escapeCsv(i < row.size() ? row.get(i) : ""));
            }
            sb.append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] xlsx(String sheetName, List<Column> columns, List<List<String>> dataRows) throws Exception {
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet(safeSheet(sheetName));
            Row head = sheet.createRow(0);
            for (int i = 0; i < columns.size(); i++) {
                head.createCell(i).setCellValue(columns.get(i).header());
            }
            int r = 1;
            for (List<String> row : dataRows) {
                Row excel = sheet.createRow(r++);
                for (int i = 0; i < columns.size(); i++) {
                    excel.createCell(i).setCellValue(i < row.size() ? nullToEmpty(row.get(i)) : "");
                }
            }
            book.write(out);
            return out.toByteArray();
        }
    }

    public static byte[] pdf(String title, List<Column> columns, List<List<String>> dataRows) throws Exception {
        Document doc = new Document(PageSize.A4.rotate(), 24, 24, 28, 28);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter.getInstance(doc, out);
        doc.open();
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
        Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
        Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 7);
        doc.add(new Paragraph(title == null || title.isBlank() ? "Export" : title, titleFont));
        doc.add(new Paragraph(" "));
        PdfPTable table = new PdfPTable(Math.max(columns.size(), 1));
        table.setWidthPercentage(100);
        for (Column c : columns) {
            PdfPCell cell = new PdfPCell(new Phrase(c.header(), headFont));
            cell.setBackgroundColor(new Color(0xEE, 0xF2, 0xF9));
            cell.setHorizontalAlignment(Element.ALIGN_LEFT);
            table.addCell(cell);
        }
        for (List<String> row : dataRows) {
            for (int i = 0; i < columns.size(); i++) {
                table.addCell(new Phrase(i < row.size() ? nullToEmpty(row.get(i)) : "", cellFont));
            }
        }
        doc.add(table);
        doc.close();
        return out.toByteArray();
    }

    private static String escapeCsv(String value) {
        String v = nullToEmpty(value);
        if (v.indexOf(',') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0) {
            return '"' + v.replace("\"", "\"\"") + '"';
        }
        return v;
    }

    private static String nullToEmpty(String v) {
        return v == null ? "" : v;
    }

    private static String safeSheet(String name) {
        String n = name == null || name.isBlank() ? "Sheet1" : name.replaceAll("[\\\\/*?\\[\\]]", " ");
        return n.length() > 31 ? n.substring(0, 31) : n;
    }
}
