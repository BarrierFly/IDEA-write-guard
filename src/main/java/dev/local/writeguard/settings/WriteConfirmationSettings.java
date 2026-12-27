package dev.local.writeguard.settings;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import org.jetbrains.annotations.NotNull;

/**
 * 应用级持久化设置：是否启用文件写入确认，默认开启。
 */
@State(name = "WriteConfirmationSettings", storages = @Storage("writeConfirmation.xml"))
public final class WriteConfirmationSettings implements PersistentStateComponent<WriteConfirmationSettings.State> {
    public static final class State {
        public volatile boolean enabled = true;

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof State state)) return false;
            return enabled == state.enabled;
        }

        @Override
        public int hashCode() {
            return Boolean.hashCode(enabled);
        }
    }

    private volatile State state = new State();

    public static WriteConfirmationSettings getInstance() {
        return ApplicationManager.getApplication().getService(WriteConfirmationSettings.class);
    }

    public boolean isEnabled() {
        return state.enabled;
    }

    public void setEnabled(boolean enabled) {
        state.enabled = enabled;
    }

    @Override
    public @NotNull State getState() {
        return state;
    }

    @Override
    public void loadState(@NotNull State state) {
        this.state = state;
    }
}
