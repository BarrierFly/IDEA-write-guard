package dev.local.writeguard;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.Messages;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.JBLabel;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;

/**
 * 文件写入前的模态确认对话框。默认按钮与初始焦点都在“取消”上，降低误确认风险。
 */
public final class WriteConfirmationDialog extends DialogWrapper {
    private final WriteOperation operation;

    public WriteConfirmationDialog(@Nullable Project project, @NotNull WriteOperation operation) {
        super(project, true);
        this.operation = operation;
        setTitle(WriteConfirmationBundle.message("dialog.title"));
        setOKButtonText(WriteConfirmationBundle.message("dialog.confirm"));
        setCancelButtonText(WriteConfirmationBundle.message("dialog.cancel"));
        setResizable(false);
        init();
    }

    @Override
    protected void createDefaultActions() {
        super.createDefaultActions();
        // 安全默认值：回车、初始焦点都落到“取消”，只有显式点击“确认写入”才继续。
        myOKAction.putValue("DefaultAction", null);
        myCancelAction.putValue("DefaultAction", Boolean.TRUE);
        myCancelAction.putValue("FocusedAction", Boolean.TRUE);
    }

    @Override
    protected @Nullable JComponent createCenterPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBorder(JBUI.Borders.empty(12, 12, 8, 12));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        JLabel icon = new JLabel(Messages.getWarningIcon());
        header.add(icon, BorderLayout.WEST);
        JLabel headerLabel = new JLabel(WriteConfirmationBundle.message("dialog.header"));
        headerLabel.setFont(headerLabel.getFont().deriveFont(Font.BOLD, headerLabel.getFont().getSize2D() + 2f));
        header.add(headerLabel, BorderLayout.CENTER);
        panel.add(header, BorderLayout.NORTH);

        FormBuilder builder = FormBuilder.createFormBuilder()
                .addLabeledComponent(
                        new JBLabel(WriteConfirmationBundle.message("dialog.operation") + "："),
                        new JBLabel(WriteConfirmationBundle.message(operation.getKind().getMessageKey())))
                .addLabeledComponent(
                        new JBLabel(WriteConfirmationBundle.message("dialog.target") + "："),
                        createValueComponent(operation.getTargetPath(), 2));

        String detail = operation.getDetail();
        if (detail != null && !detail.isBlank()) {
            builder.addLabeledComponent(
                    new JBLabel(WriteConfirmationBundle.message("dialog.detail") + "："),
                    createValueComponent(detail, 2));
        }
        panel.add(builder.getPanel(), BorderLayout.CENTER);

        JBLabel hint = new JBLabel("<html>" + WriteConfirmationBundle.message("dialog.hint") + "</html>");
        hint.setForeground(JBColor.namedColor("Label.infoForeground", JBColor.GRAY));
        panel.add(hint, BorderLayout.SOUTH);

        panel.setPreferredSize(new Dimension(540, panel.getPreferredSize().height));
        return panel;
    }

    private static JTextArea createValueComponent(String text, int rows) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setFont(UIManager.getFont("Label.font"));
        area.setRows(rows);
        area.setColumns(40);
        return area;
    }
}
