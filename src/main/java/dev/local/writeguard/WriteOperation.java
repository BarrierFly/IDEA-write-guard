package dev.local.writeguard;

import com.intellij.openapi.util.io.FileUtil;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * 一次待确认的文件写入操作。
 */
public final class WriteOperation {
    public enum Kind {
        SAVE_DOCUMENT("operation.saveDocument"),
        CREATE_FILE("operation.createFile"),
        CREATE_DIRECTORY("operation.createDirectory"),
        DELETE("operation.delete"),
        MOVE("operation.move"),
        RENAME("operation.rename"),
        COPY("operation.copy");

        private final String messageKey;

        Kind(String messageKey) {
            this.messageKey = messageKey;
        }

        public String getMessageKey() {
            return messageKey;
        }
    }

    private final Kind kind;
    private final String targetPath;
    private final String detail;

    public WriteOperation(@NotNull Kind kind, @NotNull String targetPath, @Nullable String detail) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.targetPath = Objects.requireNonNull(targetPath, "targetPath");
        this.detail = detail;
    }

    public static WriteOperation of(@NotNull Kind kind, @NotNull String targetPath, @Nullable String detail) {
        return new WriteOperation(kind, targetPath, detail);
    }

    public static String displayPath(@NotNull String rawPath) {
        return FileUtil.toSystemDependentName(rawPath);
    }

    public static String childPath(@NotNull VirtualFile dir, @NotNull String name) {
        String base = dir.getPath();
        if (base.endsWith("/")) {
            return displayPath(base + name);
        }
        return displayPath(base + "/" + name);
    }

    public Kind getKind() {
        return kind;
    }

    public String getTargetPath() {
        return targetPath;
    }

    public @Nullable String getDetail() {
        return detail;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WriteOperation that)) return false;
        return kind == that.kind
                && targetPath.equals(that.targetPath)
                && Objects.equals(detail, that.detail);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, targetPath, detail);
    }

    @Override
    public String toString() {
        return "WriteOperation{" + kind + ", target='" + targetPath + "', detail='" + detail + "'}";
    }
}
