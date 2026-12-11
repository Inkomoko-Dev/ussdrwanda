package com.inkomoko.mobilebanking.utils.export;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TableExportTest {

    private static final List<TableExport.Column> ALL = List.of(
            new TableExport.Column("msisdn", "Phone"),
            new TableExport.Column("clientName", "Name"),
            new TableExport.Column("status", "Status"));

    @Test
    void selectKeepsRequestedOrderFromCatalog() {
        List<TableExport.Column> picked = TableExport.select(ALL, "status,msisdn");
        assertEquals(List.of("msisdn", "status"), picked.stream().map(TableExport.Column::key).toList());
    }

    @Test
    void selectFallsBackToAllWhenEmptyOrUnknown() {
        assertEquals(3, TableExport.select(ALL, null).size());
        assertEquals(3, TableExport.select(ALL, "nope").size());
    }

    @Test
    void csvIncludesOnlySelectedColumns() throws Exception {
        List<TableExport.Column> cols = TableExport.select(ALL, "msisdn,status");
        List<List<String>> rows = List.of(List.of("250788000001", "ACTIVE"));
        String csv = new String(TableExport.csv(cols, rows));
        assertTrue(csv.startsWith("Phone,Status"));
        assertTrue(csv.contains("250788000001,ACTIVE"));
        assertTrue(!csv.contains("Name"));
    }

    @Test
    void xlsxAndPdfProduceNonEmptyBytes() throws Exception {
        List<TableExport.Column> cols = TableExport.select(ALL, null);
        List<List<String>> rows = List.of(List.of("250788000001", "Jane", "ACTIVE"));
        assertTrue(TableExport.xlsx("Customers", cols, rows).length > 100);
        assertTrue(TableExport.pdf("Customers", cols, rows).length > 100);
    }
}
