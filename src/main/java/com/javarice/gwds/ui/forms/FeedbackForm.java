package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.IssueReport;
import com.javarice.gwds.model.ReportStatus;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import java.util.Arrays;
import javax.swing.JComboBox;
import javax.swing.JTextArea;

/**
 * Administrator: reply to an issue report and set where it stands.
 */
public class FeedbackForm extends FormPanel {

    private final JComboBox<ReportStatus> status;
    private final JTextArea feedback;

    public FeedbackForm(IssueReport report) {
        super(2);
        addSection("Report");
        JTextArea reported = Fields.area(report.getDescription(), 4);
        reported.setEditable(false);
        addField(report.getSubject(), Fields.scroll(reported), false, 2, null);
        addSection("Your reply");
        status = addField("Status", Fields.combo(Arrays.asList(ReportStatus.values())), true, 2, null);
        // a first reply usually means work has started
        status.setSelectedItem(report.getStatus() == ReportStatus.OPEN ? ReportStatus.IN_PROGRESS : report.getStatus());
        feedback = Fields.area(report.getFeedback(), 5);
        addField("Feedback", Fields.scroll(feedback), true, 2, "The reporter sees this on their Reports page");
    }

    public ReportStatus status() {
        return (ReportStatus) status.getSelectedItem();
    }

    public String feedback() {
        return feedback.getText().trim();
    }
}
