package dev.local.writeguard;

import dev.local.writeguard.settings.WriteConfirmationConfigurable;
import dev.local.writeguard.settings.WriteConfirmationSettings;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.HeavyPlatformTestCase;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 使用真实本地文件系统和 IntelliJ Platform 测试框架，验证确认与取消行为。
 */
public class WriteGuardIntegrationTest extends HeavyPlatformTestCase {
    private WriteConfirmationService service;
    private WriteConfirmationSettings settings;
    private final List<WriteOperation> operations = Collections.synchronizedList(new ArrayList<>());
    private final AtomicBoolean allowWrites = new AtomicBoolean(true);
    private VirtualFile baseDir;

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        service = ApplicationManager.getApplication().getService(WriteConfirmationService.class);
        settings = WriteConfirmationSettings.getInstance();
        settings.setEnabled(true);
        allowWrites.set(true);
        service.setDecisionProviderForTests((project, operation) -> {
            operations.add(operation);
            return allowWrites.get();
        });
        baseDir = getOrCreateProjectBaseDir();
        operations.clear();
    }

    @Override
    protected void tearDown() throws Exception {
        if (service != null) {
            service.setDecisionProviderForTests((project, operation) -> true);
        }
        if (settings != null) {
            settings.setEnabled(true);
        }
        super.tearDown();
        if (service != null) {
            service.setDecisionProviderForTests(null);
        }
    }

    public void testCreateFileCanBeCancelledAndConfirmed() throws Exception {
        operations.clear();

        allowWrites.set(false);
        assertThrows(WriteCancelledException.class,
                () -> baseDir.createChildData(this, "created.txt"));
        assertNull("取消后不应创建文件", baseDir.findChild("created.txt"));
        assertSingleOperation(WriteOperation.Kind.CREATE_FILE, "created.txt");

        allowWrites.set(true);
        runWriteAction(() -> {
            VirtualFile created = baseDir.createChildData(this, "created.txt");
            assertNotNull(created);
            assertTrue(created.isValid());
        });
        assertNotNull("确认后应创建文件", baseDir.findChild("created.txt"));
    }

    public void testCreateDirectoryCanBeCancelledAndConfirmed() throws Exception {
        operations.clear();

        allowWrites.set(false);
        assertThrows(WriteCancelledException.class,
                () -> baseDir.createChildDirectory(this, "created-dir"));
        assertNull("取消后不应创建目录", baseDir.findChild("created-dir"));
        assertSingleOperation(WriteOperation.Kind.CREATE_DIRECTORY, "created-dir");

        allowWrites.set(true);
        runWriteAction(() -> baseDir.createChildDirectory(this, "created-dir"));
        VirtualFile created = baseDir.findChild("created-dir");
        assertNotNull("确认后应创建目录", created);
        assertTrue(created.isDirectory());
    }

    public void testDeleteCanBeCancelledAndConfirmed() throws Exception {
        VirtualFile file = createFile("to-delete.txt");
        operations.clear();

        allowWrites.set(false);
        assertThrows(WriteCancelledException.class, () -> file.delete(this));
        assertTrue("取消后文件仍应有效", file.isValid());
        assertNotNull("取消后文件仍应存在于 VFS", baseDir.findChild("to-delete.txt"));
        assertSingleOperation(WriteOperation.Kind.DELETE, "to-delete.txt");

        allowWrites.set(true);
        runWriteAction(() -> file.delete(this));
        assertFalse("确认后文件应失效", file.isValid());
        assertNull("确认后文件应从 VFS 移除", baseDir.findChild("to-delete.txt"));
    }

    public void testRenameCanBeCancelledAndConfirmed() throws Exception {
        VirtualFile file = createFile("old-name.txt");
        operations.clear();

        allowWrites.set(false);
        assertThrows(WriteCancelledException.class, () -> file.rename(this, "new-name.txt"));
        assertEquals("old-name.txt", file.getName());
        assertNotNull(baseDir.findChild("old-name.txt"));
        assertNull(baseDir.findChild("new-name.txt"));
        assertSingleOperation(WriteOperation.Kind.RENAME, "old-name.txt");

        allowWrites.set(true);
        runWriteAction(() -> file.rename(this, "new-name.txt"));
        assertEquals("new-name.txt", file.getName());
        assertNotNull(baseDir.findChild("new-name.txt"));
        assertNull(baseDir.findChild("old-name.txt"));
    }

    public void testMoveCanBeCancelledAndConfirmed() throws Exception {
        VirtualFile file = createFile("to-move.txt");
        VirtualFile targetDir = createDirectory("move-target");
        operations.clear();

        allowWrites.set(false);
        assertThrows(WriteCancelledException.class, () -> file.move(this, targetDir));
        assertEquals(baseDir, file.getParent());
        assertNotNull(baseDir.findChild("to-move.txt"));
        assertNull(targetDir.findChild("to-move.txt"));
        assertSingleOperation(WriteOperation.Kind.MOVE, "to-move.txt");

        allowWrites.set(true);
        runWriteAction(() -> file.move(this, targetDir));
        assertEquals(targetDir, file.getParent());
        assertNotNull(targetDir.findChild("to-move.txt"));
        assertNull(baseDir.findChild("to-move.txt"));
    }

    public void testCopyCanBeCancelledAndConfirmed() throws Exception {
        VirtualFile file = createFile("copy-source.txt");
        VirtualFile targetDir = createDirectory("copy-target");
        operations.clear();

        allowWrites.set(false);
        assertThrows(WriteCancelledException.class, () -> file.copy(this, targetDir, "copy-result.txt"));
        assertNull(targetDir.findChild("copy-result.txt"));
        assertSingleOperation(WriteOperation.Kind.COPY, "copy-result.txt");

        allowWrites.set(true);
        runWriteAction(() -> {
            VirtualFile copy = file.copy(this, targetDir, "copy-result.txt");
            assertNotNull(copy);
            assertTrue(copy.isValid());
        });
        assertNotNull(targetDir.findChild("copy-result.txt"));
    }

    public void testDocumentSaveIsConfirmedOnceAndVetoLeavesDocumentUnsaved() throws Exception {
        VirtualFile file = createFile("save-test.txt");
        Document document = FileDocumentManager.getInstance().getDocument(file);
        assertNotNull("应能取得文档", document);
        operations.clear();

        allowWrites.set(false);
        WriteCommandAction.runWriteCommandAction(getProject(),
                () -> document.insertString(document.getTextLength(), "-new"));
        FileDocumentManager.getInstance().saveDocument(document);

        assertEquals("取消保存后磁盘内容不应变化", "old", VfsUtilCore.loadText(file));
        assertTrue("取消保存后文档应保持未保存状态", FileDocumentManager.getInstance().isDocumentUnsaved(document));
        assertSingleOperation(WriteOperation.Kind.SAVE_DOCUMENT, "save-test.txt");

        allowWrites.set(true);
        FileDocumentManager.getInstance().saveDocument(document);
        assertEquals("old-new", VfsUtilCore.loadText(file));
        assertFalse(FileDocumentManager.getInstance().isDocumentUnsaved(document));
        assertEquals("一次文档保存只应触发一次确认", 2, operations.size());
        assertEquals(WriteOperation.Kind.SAVE_DOCUMENT, operations.get(1).getKind());
    }

    public void testDisabledSwitchSkipsAllConfirmations() throws Exception {
        VirtualFile file = createFile("disabled-test.txt");
        Document document = FileDocumentManager.getInstance().getDocument(file);
        assertNotNull("应能取得文档", document);
        settings.setEnabled(false);
        operations.clear();
        allowWrites.set(false); // 若仍弹确认，就会被拒绝，测试即可发现。

        WriteCommandAction.runWriteCommandAction(getProject(),
                () -> document.insertString(document.getTextLength(), "-new"));
        FileDocumentManager.getInstance().saveDocument(document);
        assertEquals("old-new", VfsUtilCore.loadText(file));
        assertFalse(FileDocumentManager.getInstance().isDocumentUnsaved(document));

        runWriteAction(() -> baseDir.createChildData(this, "disabled-created.txt"));
        assertNotNull(baseDir.findChild("disabled-created.txt"));
        assertTrue("关闭开关后不应触发确认", operations.isEmpty());
    }

    public void testPluginExtensionsAreRegistered() {
        assertNotNull("工具菜单开关动作应已注册", ActionManager.getInstance().getAction("WriteGuard.Toggle"));
        assertNotNull("通知组应已注册",
                NotificationGroupManager.getInstance().getNotificationGroup("WriteConfirmation.Notifications"));
        assertEquals("文件写入确认", new WriteConfirmationConfigurable().getDisplayName());
    }

    public void testNestedConfirmationRequestIsCancelled() {
        AtomicReference<Boolean> nestedResult = new AtomicReference<>();
        service.setDecisionProviderForTests((project, operation) -> {
            if (operation.getKind() == WriteOperation.Kind.SAVE_DOCUMENT) {
                nestedResult.set(service.confirm(project,
                        WriteOperation.of(WriteOperation.Kind.CREATE_FILE, "nested.txt", null)));
                return true;
            }
            return false;
        });

        boolean outerResult = service.confirm(getProject(),
                WriteOperation.of(WriteOperation.Kind.SAVE_DOCUMENT, "outer.txt", null));
        assertTrue("外层请求应得到允许", outerResult);
        assertEquals("弹窗期间的嵌套写入请求应被取消", Boolean.FALSE, nestedResult.get());
    }

    public void testConfirmationDialogDefaultsToCancel() throws Exception {
        WriteConfirmationDialog dialog = new WriteConfirmationDialog(
                getProject(),
                WriteOperation.of(WriteOperation.Kind.DELETE, "C:\\temp\\demo.txt", "将删除该文件"));
        try {
            java.lang.reflect.Field okField = com.intellij.openapi.ui.DialogWrapper.class.getDeclaredField("myOKAction");
            java.lang.reflect.Field cancelField = com.intellij.openapi.ui.DialogWrapper.class.getDeclaredField("myCancelAction");
            okField.setAccessible(true);
            cancelField.setAccessible(true);
            javax.swing.Action okAction = (javax.swing.Action) okField.get(dialog);
            javax.swing.Action cancelAction = (javax.swing.Action) cancelField.get(dialog);
            assertNull("确认按钮不应是默认按钮", okAction.getValue("DefaultAction"));
            assertEquals(Boolean.TRUE, cancelAction.getValue("DefaultAction"));
            assertEquals(Boolean.TRUE, cancelAction.getValue("FocusedAction"));
        } finally {
            java.awt.Window window = dialog.getPeer() == null ? null : dialog.getPeer().getWindow();
            if (window != null) {
                window.dispose();
            }
        }
    }

    private VirtualFile createFile(@NotNull String name) {
        runWriteAction(() -> {
            if (baseDir.findChild(name) == null) {
                VirtualFile created = baseDir.createChildData(this, name);
                created.setBinaryContent("old".getBytes(StandardCharsets.UTF_8));
            }
        });
        VirtualFile file = baseDir.findChild(name);
        assertNotNull("测试文件应存在：" + name, file);
        return file;
    }

    private VirtualFile createDirectory(@NotNull String name) {
        runWriteAction(() -> {
            if (baseDir.findChild(name) == null) {
                baseDir.createChildDirectory(this, name);
            }
        });
        VirtualFile dir = baseDir.findChild(name);
        assertNotNull("测试目录应存在：" + name, dir);
        return dir;
    }

    private void assertSingleOperation(WriteOperation.Kind expectedKind, String targetFragment) {
        assertEquals("应只触发一次确认，实际操作：" + operations, 1, operations.size());
        WriteOperation operation = operations.get(0);
        assertEquals(expectedKind, operation.getKind());
        assertTrue("目标路径应包含 " + targetFragment + "，实际为 " + operation.getTargetPath(),
                operation.getTargetPath().contains(targetFragment));
    }

    private void runWriteAction(@NotNull ThrowingRunnable action) {
        Throwable thrown = runWriteActionCapturing(action);
        if (thrown != null) {
            throw new AssertionError("写入操作意外失败", thrown);
        }
    }

    private Throwable runWriteActionCapturing(@NotNull ThrowingRunnable action) {
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        ApplicationManager.getApplication().runWriteAction(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                thrown.set(t);
            }
        });
        return thrown.get();
    }

    private <T extends Throwable> T assertThrows(Class<T> expected, @NotNull ThrowingRunnable action) {
        Throwable thrown = runWriteActionCapturing(action);
        assertNotNull("应抛出 " + expected.getSimpleName() + "，但操作正常完成", thrown);
        if (!expected.isInstance(thrown)) {
            throw new AssertionError("应抛出 " + expected.getSimpleName() + "，实际为 " + thrown, thrown);
        }
        return expected.cast(thrown);
    }
}
