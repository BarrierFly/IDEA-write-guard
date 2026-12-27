package dev.local.writeguard;

import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 负责向用户询问是否允许本次写入。生产环境使用模态对话框，测试环境可替换为可编程实现。
 */
@FunctionalInterface
public interface ConfirmationDecisionProvider {
    boolean confirm(@Nullable Project project, @NotNull WriteOperation operation);
}
