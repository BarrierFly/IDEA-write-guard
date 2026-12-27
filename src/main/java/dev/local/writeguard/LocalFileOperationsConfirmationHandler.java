package dev.local.writeguard;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectLocator;
import com.intellij.openapi.vfs.LocalFileOperationsHandler;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.util.ThrowableConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;

/**
 * 拦截本地文件系统的结构变更：新建、删除、移动、重命名、复制。
 *
 * <p>确认通过时返回 false/null，让平台执行原本的磁盘操作；用户取消时抛出
 * {@link WriteCancelledException}，使调用方和 VFS 都不会继续处理该事件。</p>
 */
public final class LocalFileOperationsConfirmationHandler implements LocalFileOperationsHandler {
    @Override
    public boolean delete(@NotNull VirtualFile file) throws IOException {
        String detail = file.isDirectory()
                ? WriteConfirmationBundle.message("detail.deleteDirectory")
                : WriteConfirmationBundle.message("detail.deleteFile");
        requireConfirmation(file, WriteOperation.Kind.DELETE, WriteOperation.displayPath(file.getPath()), detail);
        return false;
    }

    @Override
    public boolean move(@NotNull VirtualFile file, @NotNull VirtualFile toDir) throws IOException {
        String detail = WriteConfirmationBundle.message("detail.moveTo", WriteOperation.displayPath(toDir.getPath()));
        requireConfirmation(file, WriteOperation.Kind.MOVE, WriteOperation.displayPath(file.getPath()), detail);
        return false;
    }

    @Override
    public @Nullable File copy(@NotNull VirtualFile file, @NotNull VirtualFile toDir, @NotNull String copyName) throws IOException {
        String detail = WriteConfirmationBundle.message("detail.copyFrom", WriteOperation.displayPath(file.getPath()));
        requireConfirmation(toDir, WriteOperation.Kind.COPY, WriteOperation.childPath(toDir, copyName), detail);
        return null;
    }

    @Override
    public boolean rename(@NotNull VirtualFile file, @NotNull String newName) throws IOException {
        String detail = WriteConfirmationBundle.message("detail.renameTo", newName);
        requireConfirmation(file, WriteOperation.Kind.RENAME, WriteOperation.displayPath(file.getPath()), detail);
        return false;
    }

    @Override
    public boolean createFile(@NotNull VirtualFile dir, @NotNull String name) throws IOException {
        requireConfirmation(dir, WriteOperation.Kind.CREATE_FILE, WriteOperation.childPath(dir, name), null);
        return false;
    }

    @Override
    public boolean createDirectory(@NotNull VirtualFile dir, @NotNull String name) throws IOException {
        requireConfirmation(dir, WriteOperation.Kind.CREATE_DIRECTORY, WriteOperation.childPath(dir, name), null);
        return false;
    }

    @Override
    public void afterDone(@NotNull ThrowableConsumer<? super LocalFileOperationsHandler, ? extends IOException> invoker) {
        // 本处理器只负责前置确认，实际写入仍由平台核心逻辑完成。
    }

    private static void requireConfirmation(@NotNull VirtualFile contextFile,
                                            @NotNull WriteOperation.Kind kind,
                                            @NotNull String targetPath,
                                            @Nullable String detail) throws WriteCancelledException {
        WriteConfirmationService service = ApplicationManager.getApplication().getService(WriteConfirmationService.class);
        if (!service.isEnabled()) {
            return;
        }
        Project project = ProjectLocator.getInstance().guessProjectForFile(contextFile);
        WriteOperation operation = WriteOperation.of(kind, targetPath, detail);
        if (!service.confirm(project, operation)) {
            throw new WriteCancelledException();
        }
    }
}
