package dev.local.writeguard;

import dev.local.writeguard.settings.WriteConfirmationSettings;
import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 写入确认的总入口：统一处理开关、重入保护与决策提供者。
 */
public final class WriteConfirmationService {
    private static final Logger LOG = Logger.getInstance(WriteConfirmationService.class);

    private final AtomicBoolean prompting = new AtomicBoolean(false);
    private volatile ConfirmationDecisionProvider decisionProvider = new DialogConfirmationDecisionProvider();

    public boolean isEnabled() {
        return WriteConfirmationSettings.getInstance().isEnabled();
    }

    /**
     * @return true 表示允许继续写入；false 表示用户取消，调用方必须中止写入。
     */
    public boolean confirm(@Nullable Project project, @NotNull WriteOperation operation) {
        if (!isEnabled()) {
            return true;
        }
        // 弹窗期间可能触发自动保存或其它嵌套写入；嵌套请求无法再次弹窗，出于安全考虑直接取消。
        if (!prompting.compareAndSet(false, true)) {
            LOG.debug("Nested write confirmation request was cancelled: " + operation);
            return false;
        }
        try {
            return decisionProvider.confirm(project, operation);
        } finally {
            prompting.set(false);
        }
    }

    @VisibleForTesting
    public void setDecisionProviderForTests(@Nullable ConfirmationDecisionProvider provider) {
        this.decisionProvider = provider == null ? new DialogConfirmationDecisionProvider() : provider;
    }

    private static final class DialogConfirmationDecisionProvider implements ConfirmationDecisionProvider {
        @Override
        public boolean confirm(@Nullable Project project, @NotNull WriteOperation operation) {
            Application application = ApplicationManager.getApplication();
            if (application.isHeadlessEnvironment()) {
                // 测试环境通常无界面；单元测试应通过 setDecisionProviderForTests 注入决策。
                LOG.warn("Write confirmation skipped in headless environment: " + operation);
                return true;
            }
            if (application.isDispatchThread()) {
                return showDialog(project, operation);
            }
            AtomicBoolean result = new AtomicBoolean(false);
            application.invokeAndWait(() -> result.set(showDialog(project, operation)));
            return result.get();
        }

        private static boolean showDialog(@Nullable Project project, @NotNull WriteOperation operation) {
            return new WriteConfirmationDialog(project, operation).showAndGet();
        }
    }
}
