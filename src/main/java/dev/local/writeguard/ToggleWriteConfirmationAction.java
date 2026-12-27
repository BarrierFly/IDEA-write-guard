package dev.local.writeguard;

import dev.local.writeguard.settings.WriteConfirmationSettings;
import com.intellij.notification.Notification;
import com.intellij.notification.NotificationGroup;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.ToggleAction;
import org.jetbrains.annotations.NotNull;

/**
 * 工具菜单中的快捷开关：文件写入确认。
 */
public final class ToggleWriteConfirmationAction extends ToggleAction {
    public ToggleWriteConfirmationAction() {
        super(
                WriteConfirmationBundle.message("action.text"),
                WriteConfirmationBundle.message("action.description"),
                null);
    }

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public boolean isSelected(@NotNull AnActionEvent e) {
        return WriteConfirmationSettings.getInstance().isEnabled();
    }

    @Override
    public void setSelected(@NotNull AnActionEvent e, boolean state) {
        WriteConfirmationSettings.getInstance().setEnabled(state);
        NotificationGroup group = NotificationGroupManager.getInstance()
                .getNotificationGroup("WriteConfirmation.Notifications");
        if (group != null) {
            Notification notification = group.createNotification(
                    WriteConfirmationBundle.message("notification.title"),
                    WriteConfirmationBundle.message(state ? "notification.enabled" : "notification.disabled"),
                    state ? NotificationType.INFORMATION : NotificationType.WARNING);
            notification.notify(e.getProject());
        }
    }
}
