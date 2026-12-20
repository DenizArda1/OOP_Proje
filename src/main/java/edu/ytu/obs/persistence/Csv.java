package edu.ytu.obs.persistence;

import java.util.ArrayList;
import java.util.List;

// AI: Claude Code (Opus 5.5) — reviewed by Berrak Başak, 20.12.2026 — CSV line writing and parsing (RFC 4180 quoting)
final class Csv {

    // One record of a file: its first line number, its fields and its original text.
    record Row(int lineNumber, List<String> fields, String raw) {
    }

    private Csv() {
    }

    // A field with a comma, quote or line break is put in quotes; quotes inside it are doubled.
    static String line(List<String> fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            String field = fields.get(i) == null ? "" : fields.get(i);
            if (field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r")) {
                line.append('"').append(field.replace("\"", "\"\"")).append('"');
            } else {
                line.append(field);
            }
        }
        return line.append("\r\n").toString();
    }

    // Splits the text into records; a quoted field may contain commas, quotes and line breaks. Blank lines are skipped.
    static List<Row> parse(String text) {
        List<Row> rows = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int line = 1;
        int rowLine = 1;
        int rowStart = 0;
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    field.append('"');
                    i += 2;
                    continue;
                }
                if (c == '"') {
                    inQuotes = false;
                } else {
                    if (c == '\n') {
                        line++;
                    }
                    field.append(c);
                }
                i++;
                continue;
            }
            if (c == '"') {
                inQuotes = true;
                i++;
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
                i++;
            } else if (c == '\r' || c == '\n') {
                fields.add(field.toString());
                field.setLength(0);
                addRow(rows, rowLine, fields, text.substring(rowStart, i));
                fields = new ArrayList<>();
                i += (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') ? 2 : 1;
                line++;
                rowLine = line;
                rowStart = i;
            } else {
                field.append(c);
                i++;
            }
        }
        if (rowStart < text.length()) {
            fields.add(field.toString());
            addRow(rows, rowLine, fields, text.substring(rowStart));
        }
        return rows;
    }

    private static void addRow(List<Row> rows, int lineNumber, List<String> fields, String raw) {
        if (fields.size() == 1 && fields.get(0).isEmpty() && raw.isEmpty()) {
            return;
        }
        rows.add(new Row(lineNumber, List.copyOf(fields), raw));
    }
}
