package com.inkomoko.mobilebanking.controllers.admin;

import com.inkomoko.mobilebanking.models.AuditLog;
import com.inkomoko.mobilebanking.models.api.ApiResponse;
import com.inkomoko.mobilebanking.models.dto.ReportSummary;
import com.inkomoko.mobilebanking.repositories.AuditLogRepository;
import com.inkomoko.mobilebanking.services.ReportService;
import com.inkomoko.mobilebanking.utils.DateUtility;
import com.inkomoko.mobilebanking.utils.PhoneUtils;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Data for the operational reporting dashboard and audit trail. */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin - Reports & Audit")
@RequiredArgsConstructor
public class AdminReportController {

    private final ReportService reportService;
    private final AuditLogRepository auditRepo;

    @GetMapping("/reports/summary")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    @Operation(summary = "Sessions, completion/abandonment, response time, auth failures, repayments by status")
    public ResponseEntity<ApiResponse<ReportSummary>> summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : DateUtility.todayKigali();
        LocalDate start = from != null ? from : end.withDayOfMonth(1);
        return ResponseEntity.ok(ApiResponse.ok("Summary",
                reportService.summary(start.atStartOfDay(), end.plusDays(1).atStartOfDay().minusNanos(1))));
    }

    @GetMapping("/reports/summary/export")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    @Operation(summary = "Export dashboard summary metrics as CSV, Excel or PDF")
    public ResponseEntity<byte[]> exportSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) String columns) {
        LocalDate end = to != null ? to : DateUtility.todayKigali();
        LocalDate start = from != null ? from : end.withDayOfMonth(1);
        ReportSummary s = reportService.summary(start.atStartOfDay(), end.plusDays(1).atStartOfDay().minusNanos(1));
        Format fmt = Format.of(format);
        List<Column> cols = TableExport.select(ExportColumns.REPORT_SUMMARY, columns);
        List<Map.Entry<String, String>> metrics = summaryRows(s);
        return TableExport.attachment(fmt, "report-summary_" + start + "_to_" + end, "Report summary", cols,
                TableExport.rows(cols, metrics, e -> key -> switch (key) {
                    case "metric" -> e.getKey();
                    case "value" -> e.getValue();
                    default -> "";
                }));
    }

    @GetMapping("/reports/by-day/export")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    @Operation(summary = "Export daily session totals as CSV, Excel or PDF")
    public ResponseEntity<byte[]> exportByDay(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) String columns) {
        LocalDate end = to != null ? to : DateUtility.todayKigali();
        LocalDate start = from != null ? from : end.withDayOfMonth(1);
        ReportSummary s = reportService.summary(start.atStartOfDay(), end.plusDays(1).atStartOfDay().minusNanos(1));
        Format fmt = Format.of(format);
        List<Column> cols = TableExport.select(ExportColumns.REPORT_BY_DAY, columns);
        return TableExport.attachment(fmt, "report-by-day_" + start + "_to_" + end, "Sessions by day", cols,
                TableExport.rows(cols, s.byDay(), d -> key -> switch (key) {
                    case "day" -> d.day() == null ? "" : d.day().toString();
                    case "sessions" -> String.valueOf(d.sessions());
                    case "phones" -> String.valueOf(d.phones());
                    default -> "";
                }));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("hasAuthority('AUDIT_VIEW')")
    public ResponseEntity<ApiResponse<Page<AuditLog>>> audit(
            @RequestParam(required = false) String actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200));
        Page<AuditLog> result = actor == null || actor.isBlank()
                ? auditRepo.findAllByOrderByLoggedAtDesc(pr)
                : auditRepo.findByActorOrderByLoggedAtDesc(actor.matches("[+0-9]+") ? PhoneUtils.purify(actor) : actor, pr);
        return ResponseEntity.ok(ApiResponse.ok("Audit log", result));
    }

    @GetMapping("/audit-logs/export")
    @PreAuthorize("hasAuthority('AUDIT_VIEW')")
    @Operation(summary = "Export audit log as CSV, Excel or PDF")
    public ResponseEntity<byte[]> exportAudit(
            @RequestParam(required = false) String actor,
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) String columns) {
        PageRequest pr = PageRequest.of(0, 50_000);
        List<AuditLog> rows = (actor == null || actor.isBlank()
                ? auditRepo.findAllByOrderByLoggedAtDesc(pr)
                : auditRepo.findByActorOrderByLoggedAtDesc(actor.matches("[+0-9]+") ? PhoneUtils.purify(actor) : actor, pr)
        ).getContent();
        Format fmt = Format.of(format);
        List<Column> cols = TableExport.select(ExportColumns.AUDIT, columns);
        return TableExport.attachment(fmt, "audit-log", "Audit log", cols,
                TableExport.rows(cols, rows, a -> key -> switch (key) {
                    case "loggedAt" -> text(a.getLoggedAt());
                    case "actor" -> text(a.getActor());
                    case "channel" -> text(a.getChannel());
                    case "ipAddress" -> text(a.getIpAddress());
                    case "ipCountry" -> text(a.getIpCountry());
                    case "action" -> text(a.getAction());
                    case "resource" -> text(a.getResource());
                    case "success" -> a.isSuccess() ? "OK" : "Failed";
                    case "detail" -> text(a.getDetail());
                    default -> "";
                }));
    }

    private static List<Map.Entry<String, String>> summaryRows(ReportSummary s) {
        List<Map.Entry<String, String>> rows = new ArrayList<>();
        rows.add(Map.entry("From", text(s.from())));
        rows.add(Map.entry("To", text(s.to())));
        rows.add(Map.entry("Sessions", String.valueOf(s.sessions())));
        rows.add(Map.entry("Authenticated sessions", String.valueOf(s.authenticatedSessions())));
        rows.add(Map.entry("Completed sessions", String.valueOf(s.completedSessions())));
        rows.add(Map.entry("Abandoned sessions", String.valueOf(s.abandonedSessions())));
        rows.add(Map.entry("Consent declined", String.valueOf(s.consentDeclined())));
        rows.add(Map.entry("Not registered", String.valueOf(s.notRegistered())));
        rows.add(Map.entry("Completion rate %", String.valueOf(s.completionRatePct())));
        rows.add(Map.entry("Abandonment rate %", String.valueOf(s.abandonmentRatePct())));
        rows.add(Map.entry("Requests", String.valueOf(s.requests())));
        rows.add(Map.entry("Avg response ms", String.valueOf(s.avgResponseMs())));
        rows.add(Map.entry("Login failures", String.valueOf(s.loginFailures())));
        rows.add(Map.entry("PIN locks", String.valueOf(s.pinLocks())));
        rows.add(Map.entry("Pending reconciliation", String.valueOf(s.pendingReconciliationActions())));
        if (s.repaymentCountByStatus() != null) {
            s.repaymentCountByStatus().forEach((k, v) -> rows.add(Map.entry("Repayments " + k, String.valueOf(v))));
        }
        if (s.repaymentAmountByStatus() != null) {
            s.repaymentAmountByStatus().forEach((k, v) -> rows.add(Map.entry("Repayment amount " + k, text(v))));
        }
        return rows;
    }

    private static String text(Object v) {
        return v == null ? "" : v.toString();
    }
}
