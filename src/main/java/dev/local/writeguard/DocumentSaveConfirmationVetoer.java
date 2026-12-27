package dev.local.writeguard;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileDocumentSynchronizationVetoer;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectLocator;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

/**
 * 拦截编辑器文档保存（Ctrl+S、Save All、自动保存等）。
 */
public final class DocumentSaveConfirmationVetoer extends FileDocumentSynchronizationVetoer {
    @Override
    public boolean maySaveDocument(@NotNull Document document, boolean isExplicit) {
        WriteConfirmationService service = ApplicationManager.getApplication().getService(WriteConfirmationService.class);
        if (!service.isEnabled()) {
            return true;
        }
        VirtualFile file = FileDocumentManager.getInstance().getFile(document);
        if (file == null || !file.isValid() || !file.isInLocalFileSystem()) {
            return true;
        }
        Project project = ProjectLocator.getInstance().guessProjectForFile(file);
        WriteOperation operation = WriteOperation.of(
                WriteOperation.Kind.SAVE_DOCUMENT,
                WriteOperation.displayPath(file.getPath()),
                WriteConfirmationBundle.message("detail.documentSave"));
        return service.confirm(project, operation);
    }
}
