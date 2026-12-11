package com.inkomoko.mobilebanking.utils.export;

import com.inkomoko.mobilebanking.utils.export.TableExport.Column;

import java.util.List;

/** Canonical exportable columns per report (keys match portal column ids). */
public final class ExportColumns {

    public static final List<Column> CUSTOMERS = List.of(
            new Column("msisdn", "Phone"),
            new Column("clientName", "Name"),
            new Column("status", "Status"),
            new Column("language", "Language"),
            new Column("termsAccepted", "Terms"),
            new Column("registrationChannel", "Registered via"),
            new Column("onboardedBy", "Onboarded by"),
            new Column("email", "Email"),
            new Column("clientId", "Client ID"),
            new Column("lastLoginAt", "Last login"),
            new Column("lockedAt", "Locked at"),
            new Column("createdAt", "Created"));

    public static final List<Column> SESSIONS = List.of(
            new Column("startedAt", "Started"),
            new Column("endedAt", "Ended"),
            new Column("msisdn", "Phone"),
            new Column("clientName", "Customer"),
            new Column("networkCode", "Network"),
            new Column("language", "Language"),
            new Column("status", "Outcome"),
            new Column("lastScreen", "Last screen"),
            new Column("authenticated", "Signed in"),
            new Column("screens", "Screens"),
            new Column("durationSeconds", "Duration (s)"),
            new Column("sessionId", "Session ID"));

    public static final List<Column> VISITS = List.of(
            new Column("msisdn", "Phone"),
            new Column("clientName", "Customer"),
            new Column("sessions", "Sessions"),
            new Column("completed", "Completed"),
            new Column("leftOrTimedOut", "Left / timed out"),
            new Column("notRegistered", "Not registered"),
            new Column("other", "Other"),
            new Column("screens", "Screens"),
            new Column("firstVisit", "First visit"),
            new Column("lastVisit", "Last visit"));

    public static final List<Column> REPAYMENTS = List.of(
            new Column("reference", "Reference"),
            new Column("msisdn", "Phone"),
            new Column("loanAccountNo", "Loan"),
            new Column("amount", "Amount"),
            new Column("currency", "Currency"),
            new Column("status", "Status"),
            new Column("telecom", "Network"),
            new Column("gatewayRef", "Gateway ref"),
            new Column("telecomRef", "Telecom ref"),
            new Column("fineractTxnId", "Core-banking txn"),
            new Column("createdAt", "Created"),
            new Column("paidAt", "Paid"),
            new Column("postedAt", "Posted"),
            new Column("failureReason", "Note"));

    public static final List<Column> AUDIT = List.of(
            new Column("loggedAt", "When"),
            new Column("actor", "Actor"),
            new Column("channel", "Channel"),
            new Column("ipAddress", "IP address"),
            new Column("ipCountry", "Country"),
            new Column("action", "Action"),
            new Column("resource", "Resource"),
            new Column("success", "Result"),
            new Column("detail", "Detail"));

    public static final List<Column> REPORT_SUMMARY = List.of(
            new Column("metric", "Metric"),
            new Column("value", "Value"));

    public static final List<Column> REPORT_BY_DAY = List.of(
            new Column("day", "Day"),
            new Column("sessions", "Sessions"),
            new Column("phones", "Phones"));

    private ExportColumns() {
    }
}
