package com.javarice.gwds.controller;

import com.javarice.gwds.model.IssueReport;
import com.javarice.gwds.model.ReportStatus;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.ChatService;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.forms.FeedbackForm;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Administrator: every report from clients, suppliers and riders, with Send Feedback.
 */
public class ReportController extends ModuleController<IssueReport> {

    private final java.util.function.Supplier<User> admin;

    public ReportController(Services services, java.util.function.Supplier<User> admin) {
        super(services);
        this.admin = admin;
    }

    @Override
    public String title() {
        return "User Reports";
    }

    @Override
    public String description() {
        return "Problems reported by clients, suppliers and riders. Select one and send feedback.";
    }

    @Override
    public String entityName() {
        return "Report";
    }

    @Override
    public String emptyHint() {
        return "Reports appear here when clients, suppliers or riders file them.";
    }

    @Override
    public boolean canAdd() {
        return false;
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
                Column.text("Reporter", 160, r -> r.getReporter().getFullName()),
                Column.text("Role", 90, r -> ChatService.roleLabel(r.getReporter())),
                Column.text("Category", 140, IssueReport::getCategory),
                Column.text("Subject", 220, IssueReport::getSubject),
                Column.of("Status", Column.Kind.STATUS, 110, r -> r.getStatus().toString()));
    }

    @Override
    public List<IssueReport> loadAll() {
        return services.reports.findAll();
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
        return lower(r.getCode(), r.getReporter().getFullName(), ChatService.roleLabel(r.getReporter()),
                r.getCategory(), r.getSubject(), r.getDescription(), r.getFeedback());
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
        User u = r.getReporter();
        return new RecordDetails(r.getSubject(), r.getCode() + "  •  " + r.getCategory(), r.getStatus().toString())
                .section("Reported by")
                .field("Name", u.getFullName())
                .field("Role", ChatService.roleLabel(u))
                .field("Username", u.getUsername().isEmpty() ? "-" : u.getUsername())
                .field("E-mail", u.getEmail())
                .section("Report")
                .field("Submitted", Format.dateTime(r.getSubmittedAt()))
                .field("What happened", r.getDescription())
                .section("Feedback")
                .field("Feedback", r.hasFeedback() ? r.getFeedback() : "No reply yet")
                .field("Replied by", r.getRespondedBy() == null ? "-" : r.getRespondedBy().getFullName())
                .field("Replied on", r.getRespondedAt() == null ? "-" : Format.dateTime(r.getRespondedAt()));
    }

    @Override
    public List<ExtraAction<IssueReport>> extraActions() {
        return List.of(new ExtraAction<>("Send Feedback", AppButton.Variant.PRIMARY, r -> true, (owner, r) -> {
            FeedbackForm form = new FeedbackForm(r);
            IssueReport saved = showForm(owner, "Feedback on " + r.getCode(),
                    "From " + r.getReporter().getFullName() + " (" + ChatService.roleLabel(r.getReporter()) + ")",
                    form, "Send Feedback", () -> services.reports.respond(admin.get(), r.getId(), form.feedback(), form.status()));
            return saved == null ? null : "Feedback sent to " + r.getReporter().getFullName() + ". " + r.getCode() + " is " + r.getStatus() + ".";
        }));
    }

    @Override
    public IssueReport create(Window owner) {
        return null;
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
