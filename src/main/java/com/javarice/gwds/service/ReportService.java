package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.IssueReport;
import com.javarice.gwds.model.ReportStatus;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Issue reports: clients, suppliers and riders report problems; administrators read every
 * report and reply with feedback and a status.
 */
public class ReportService {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public ReportService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    /** A client, supplier or rider files a new report; it starts Open. */
    public IssueReport submit(User reporter, String category, String subject, String description) throws ValidationException {
        return submitAt(reporter, category, subject, description, LocalDateTime.now());
    }

    /** {@link #submit} with a chosen time (sample data). */
    public IssueReport submitAt(User reporter, String category, String subject, String description, LocalDateTime when)
            throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSelf(reporter, "You can only file issue reports under your own account.");
            Validators.require(reporter instanceof Customer || reporter instanceof Supplier || reporter instanceof Rider,
                    "Only clients, suppliers and riders can file reports.");
            Validators.require(category != null && IssueReport.CATEGORIES.contains(category), "Choose a report category.");
            IssueReport r = new IssueReport();
            r.setReporter(reporter);
            r.setCategory(category);
            r.setSubject(Validators.requireText(subject, "Subject", 120));
            r.setDescription(Validators.requireText(description, "Description", 2000));
            r.setStatus(ReportStatus.OPEN);
            r.setSubmittedAt(when);
            store.issueReports().insert(r);
            return r;
        });
    }

    /** Every report, newest first (the administrator's view). */
    public List<IssueReport> findAll() {
        return store.issueReports().findAll().stream()
                .sorted(Comparator.comparing(IssueReport::getSubmittedAt).reversed())
                .collect(Collectors.toList());
    }

    /** The reports one user filed, newest first. */
    public List<IssueReport> reportsOf(User reporter) {
        return findAll().stream()
                .filter(r -> reporter != null && r.getReporter() != null && r.getReporter().getId() == reporter.getId())
                .collect(Collectors.toList());
    }

    public long openCount() {
        return store.issueReports().findAll().stream().filter(r -> r.getStatus() != ReportStatus.RESOLVED).count();
    }

    /** An administrator replies to a report and sets where it stands. */
    public IssueReport respond(User admin, int reportId, String feedback, ReportStatus status) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can reply to reports.");
            guard.requireSelf(admin, "Sign in as that administrator to reply to reports.");
            Validators.require(admin instanceof Administrator, "Only administrators can reply to reports.");
            IssueReport r = store.issueReports().findById(reportId)
                    .orElseThrow(() -> new ValidationException("Report #" + reportId + " no longer exists."));
            r.setFeedback(Validators.requireText(feedback, "Feedback", 2000));
            r.setStatus(Validators.requireSelected(status, "a status"));
            r.setRespondedBy(admin);
            r.setRespondedAt(LocalDateTime.now());
            return r;
        });
    }
}
