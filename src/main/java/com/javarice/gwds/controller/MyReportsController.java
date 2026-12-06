package com.javarice.gwds.controller;

import com.javarice.gwds.model.IssueReport;
import com.javarice.gwds.model.ReportStatus;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.forms.ReportForm;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Client, supplier or rider: report problems to the administrators and read their feedback.
 */
public class MyReportsController extends ModuleController<IssueReport> {

    private final User reporter;

    public MyReportsController(Services services, User reporter) {
        super(services);
        this.reporter = reporter;
    }

    @Override
    public String title() {
        return "My Reports";
    }

    @Override
    public String description() {
        return "Report a problem to the Grovia administrators. Their feedback appears here.";
    }

    @Override
    public String entityName() {
        return "Report";
    }

    @Override
    public String addLabel() {
        return "New Report";
    }

    @Override
    public String emptyTitle() {
        return "No reports yet";
    }

    @Override
    public String emptyHint() {
        return "Click \"New Report\" if something is not working.";
    }

    @Override
    public boolean canEdit() {
        return false;
    }

    @Override
    public boolean canDelete() {
        return false;
    }

    @Override
    public List<Column<IssueReport>> columns() {
        return List.of(
                Column.text("Report No.", 95, IssueReport::getCode),
                Column.of("Submitted", Column.Kind.DATETIME, 150, IssueReport::getSubmittedAt),
                Column.text("Category", 140, IssueReport::getCategory),
                Column.text("Subject", 240, IssueReport::getSubject),
                Column.text("Admin Feedback", 130, r -> r.hasFeedback() ? "Replied" : "Awaiting reply"),
                Column.of("Status", Column.Kind.STATUS, 110, r -> r.getStatus().toString()));
    }

    @Override
    public List<IssueReport> loadAll() {
        return services.reports.reportsOf(reporter);
    }

    @Override
    public int idOf(IssueReport r) {
        return r.getId();
    }

    @Override
    public String label(IssueReport r) {
        return r.getCode();
    }

    @Override
    public String searchText(IssueReport r) {
        return lower(r.getCode(), r.getCategory(), r.getSubject(), r.getDescription(), r.getFeedback());
    }

    @Override
    public List<String> filterOptions() {
        List<String> options = new ArrayList<>();
        options.add("All statuses");
        for (ReportStatus s : ReportStatus.values()) {
            options.add(s.toString());
        }
        return options;
    }

    @Override
    public boolean matchesFilter(IssueReport r, String option) {
        return r.getStatus().toString().equals(option);
    }

    @Override
    public RecordDetails details(IssueReport r) {
        return new RecordDetails(r.getSubject(), r.getCode() + "  •  " + r.getCategory(), r.getStatus().toString())
                .section("Your report")
                .field("Submitted", Format.dateTime(r.getSubmittedAt()))
                .field("What happened", r.getDescription())
                .section("Admin feedback")
                .field("Feedback", r.hasFeedback() ? r.getFeedback() : "No reply yet")
                .field("Replied by", r.getRespondedBy() == null ? "-" : r.getRespondedBy().getFullName())
                .field("Replied on", r.getRespondedAt() == null ? "-" : Format.dateTime(r.getRespondedAt()));
    }

    @Override
    public IssueReport create(Window owner) {
        ReportForm form = new ReportForm();
        return showForm(owner, "New Report", "Tell the administrators what went wrong.", form, "Send Report",
                () -> services.reports.submit(reporter, form.category(), form.subject(), form.description()));
    }

    @Override
    public IssueReport edit(Window owner, IssueReport r) {
        return null;
    }

    @Override
    protected void deleteRecord(IssueReport r) throws ValidationException {
        throw new ValidationException("Reports cannot be deleted.");
    }
}
