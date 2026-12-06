package com.javarice.gwds.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A problem a client, supplier or rider reports to the administrators, and the administrator's
 * feedback on it.
 */
public class IssueReport implements Identifiable {

    public static final List<String> CATEGORIES = List.of(
            "Bug / App problem", "Order problem", "Delivery problem", "Account", "Other");

    private int reportId;
    private User reporter;
    private String category = "";
    private String subject = "";
    private String description = "";
    private ReportStatus status = ReportStatus.OPEN;
    private LocalDateTime submittedAt = LocalDateTime.now();
    private String feedback = "";
    private User respondedBy;
    private LocalDateTime respondedAt;

    @Override
    public int getId() {
        return reportId;
    }

    @Override
    public void setId(int id) {
        this.reportId = id;
    }

    public String getCode() {
        return "RPT-" + reportId;
    }

    public User getReporter() {
        return reporter;
    }

    public void setReporter(User reporter) {
        this.reporter = reporter;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category == null ? "" : category;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject == null ? "" : subject;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public void setStatus(ReportStatus status) {
        this.status = status;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback == null ? "" : feedback;
    }

    public boolean hasFeedback() {
        return !feedback.isBlank();
    }

    public User getRespondedBy() {
        return respondedBy;
    }

    public void setRespondedBy(User respondedBy) {
        this.respondedBy = respondedBy;
    }

    public LocalDateTime getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(LocalDateTime respondedAt) {
        this.respondedAt = respondedAt;
    }
}
