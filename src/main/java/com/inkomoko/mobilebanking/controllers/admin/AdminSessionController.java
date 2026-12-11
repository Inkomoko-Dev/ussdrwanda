package com.inkomoko.mobilebanking.controllers.admin;

import com.inkomoko.mobilebanking.models.api.ApiResponse;
import com.inkomoko.mobilebanking.services.SessionAnalyticsService;
import com.inkomoko.mobilebanking.services.SessionAnalyticsService.MsisdnVisits;
import com.inkomoko.mobilebanking.services.SessionAnalyticsService.SessionSummary;
import com.inkomoko.mobilebanking.services.SessionAnalyticsService.SessionView;
import com.inkomoko.mobilebanking.utils.DateUtility;
import com.inkomoko.mobilebanking.utils.export.ExportColumns;
import com.inkomoko.mobilebanking.utils.export.TableExport;
import com.inkomoko.mobilebanking.utils.export.TableExport.Column;
import com.inkomoko.mobilebanking.utils.export.TableExport.Format;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** USSD session log and visits per phone number (the basis for checking the monthly USSD bill). */
@RestController
@RequestMapping("/api/admin/ussd-sessions")
@Tag(name = "Admin - USSD sessions")
@PreAuthorize("hasAuthority('SESSION_VIEW')")
@RequiredArgsConstructor
public class AdminSessionController {

    private static final int MAX_EXPORT_ROWS = 100_000;

    private final SessionAnalyticsService service;

    @GetMapping("/summary")
    @Operation(summary = "Sessions, unique phone numbers, outcomes, networks and daily totals for a date range")
    public ResponseEntity<ApiResponse<SessionSummary>> summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Range r = Range.of(from, to);
        return ResponseEntity.ok(ApiResponse.ok("USSD session summary", service.summary(r.start, r.end)));
    }

    @GetMapping
    @Operation(summary = "Session log, newest first; status is IN_PROGRESS, ENDED or an end reason (COMPLETED, ABANDONED, …)")
    public ResponseEntity<ApiResponse<Page<SessionView>>> sessions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String msisdn,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Range r = Range.of(from, to);
        return ResponseEntity.ok(ApiResponse.ok("USSD sessions",
                service.sessions(r.start, r.end, msisdn, status, pageRequest(page, size))));
    }

    @GetMapping("/by-msisdn")
    @Operation(summary = "Visits per phone number, most frequent first")
    public ResponseEntity<ApiResponse<Page<MsisdnVisits>>> byMsisdn(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String msisdn,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Range r = Range.of(from, to);
        return ResponseEntity.ok(ApiResponse.ok("Visits per phone number",
                service.visitsByMsisdn(r.start, r.end, msisdn, pageRequest(page, size))));
    }

    @GetMapping("/export")
    @Operation(summary = "Session log as CSV, Excel or PDF")
    public ResponseEntity<byte[]> exportSessions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String msisdn,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) String columns) {
        Range r = Range.of(from, to);
        Format fmt = Format.of(format);
        List<Column> cols = TableExport.select(ExportColumns.SESSIONS, columns);
        List<SessionView> rows = service.sessions(r.start, r.end, msisdn, status, PageRequest.of(0, MAX_EXPORT_ROWS)).getContent();
        return TableExport.attachment(fmt, "ussd-sessions_" + r.label(), "USSD sessions", cols,
                TableExport.rows(cols, rows, v -> key -> switch (key) {
                    case "startedAt" -> text(v.startedAt());
                    case "endedAt" -> text(v.endedAt());
                    case "msisdn" -> text(v.msisdn());
                    case "clientName" -> text(v.clientName());
                    case "networkCode" -> text(v.networkCode());
                    case "language" -> text(v.language());
                    case "status" -> text(v.status());
                    case "lastScreen" -> text(v.lastScreen());
                    case "authenticated" -> v.authenticated() ? "yes" : "no";
                    case "screens" -> String.valueOf(v.screens());
                    case "durationSeconds" -> String.valueOf(v.durationSeconds());
                    case "sessionId" -> text(v.sessionId());
                    default -> "";
                }));
    }

    @GetMapping("/by-msisdn/export")
    @Operation(summary = "Visits per phone number as CSV, Excel or PDF")
    public ResponseEntity<byte[]> exportByMsisdn(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String msisdn,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) String columns) {
        Range r = Range.of(from, to);
        Format fmt = Format.of(format);
        List<Column> cols = TableExport.select(ExportColumns.VISITS, columns);
        List<MsisdnVisits> rows = service.visitsByMsisdn(r.start, r.end, msisdn, PageRequest.of(0, MAX_EXPORT_ROWS)).getContent();
        return TableExport.attachment(fmt, "ussd-visits-by-phone_" + r.label(), "Visits per phone", cols,
                TableExport.rows(cols, rows, v -> key -> switch (key) {
                    case "msisdn" -> text(v.msisdn());
                    case "clientName" -> text(v.clientName());
                    case "sessions" -> String.valueOf(v.sessions());
                    case "completed" -> String.valueOf(v.completed());
                    case "leftOrTimedOut" -> String.valueOf(v.leftOrTimedOut());
                    case "notRegistered" -> String.valueOf(v.notRegistered());
                    case "other" -> String.valueOf(v.other());
                    case "screens" -> String.valueOf(v.screens());
                    case "firstVisit" -> text(v.firstVisit());
                    case "lastVisit" -> text(v.lastVisit());
                    default -> "";
                }));
    }

    private static PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200));
    }

    private static String text(Object v) {
        return v == null ? "" : v.toString();
    }

    /** Inclusive calendar-day range; defaults to the current month to date (Kigali time). */
    private record Range(LocalDate from, LocalDate to, LocalDateTime start, LocalDateTime end) {
        static Range of(LocalDate from, LocalDate to) {
            LocalDate end = to != null ? to : DateUtility.todayKigali();
            LocalDate start = from != null ? from : end.withDayOfMonth(1);
            if (start.isAfter(end)) throw new IllegalArgumentException("'from' must not be after 'to'");
            return new Range(start, end, start.atStartOfDay(), end.plusDays(1).atStartOfDay().minusNanos(1));
        }

        String label() {
            return from + "_to_" + to;
        }
    }
}
