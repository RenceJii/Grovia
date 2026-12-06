package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.IssueReport;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Client, supplier or rider: report a problem to the administrators.
 */
public class ReportForm extends FormPanel {

    private final JComboBox<String> category;
    private final JTextField subject;
    private final JTextArea description;

    public ReportForm() {
        super(2);
        category = addField("Category", Fields.combo(IssueReport.CATEGORIES), true, 2, null);
        subject = addField("Subject", Fields.text(""), true, 2, "One line, for example \"Cart total is wrong\"");
        description = Fields.area("", 6);
        addField("What happened?", Fields.scroll(description), true, 2,
                "What you did, what you expected, and what happened instead");
    }

    public String category() {
        return (String) category.getSelectedItem();
    }

    public String subject() {
        return Fields.value(subject);
    }

    public String description() {
        return description.getText().trim();
    }
}
