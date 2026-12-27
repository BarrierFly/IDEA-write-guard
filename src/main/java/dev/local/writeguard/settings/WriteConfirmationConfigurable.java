package dev.local.writeguard.settings;

import dev.local.writeguard.WriteConfirmationBundle;
import com.intellij.openapi.options.Configurable;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.util.ui.FormBuilder;
import org.jetbrains.annotations.Nullable;

import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * 设置 | 工具 | 文件写入确认
 */
public final class WriteConfirmationConfigurable implements Configurable {
    private JBCheckBox enabledCheckBox;
    private JPanel panel;

    @Override
    public String getDisplayName() {
        return WriteConfirmationBundle.message("settings.displayName");
    }

    @Override
    public @Nullable JComponent createComponent() {
        enabledCheckBox = new JBCheckBox(WriteConfirmationBundle.message("settings.enabled"));
        JBLabel note = new JBLabel("<html>" + WriteConfirmationBundle.message("settings.note") + "</html>");
        note.setForeground(JBColor.namedColor("Label.infoForeground", JBColor.GRAY));

        panel = FormBuilder.createFormBuilder()
                .addComponent(enabledCheckBox)
                .addVerticalGap(8)
                .addComponent(note)
                .addComponentFillVertically(new JPanel(), 0)
                .getPanel();
        return panel;
    }

    @Override
    public boolean isModified() {
        return enabledCheckBox != null
                && enabledCheckBox.isSelected() != WriteConfirmationSettings.getInstance().isEnabled();
    }

    @Override
    public void apply() {
        if (enabledCheckBox != null) {
            WriteConfirmationSettings.getInstance().setEnabled(enabledCheckBox.isSelected());
        }
    }

    @Override
    public void reset() {
        if (enabledCheckBox != null) {
            enabledCheckBox.setSelected(WriteConfirmationSettings.getInstance().isEnabled());
        }
    }

    @Override
    public void disposeUIResources() {
        enabledCheckBox = null;
        panel = null;
    }
}
