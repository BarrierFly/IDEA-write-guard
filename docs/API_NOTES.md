# 调研与实现说明

本文记录选择这些拦截点（以及放弃某些方案）的依据，便于后续升级 IDEA 大版本时复查。

## 1. 文档保存：`FileDocumentSynchronizationVetoer`

- 扩展点：`com.intellij.fileDocumentSynchronizationVetoer`
- 接口：`com.intellij.openapi.fileEditor.FileDocumentSynchronizationVetoer`
- 关键方法：`boolean maySaveDocument(Document document, boolean isExplicit)`

依据：在 IntelliJ IDEA 2026.1.3 的 `FileDocumentManagerImpl` 中，`doSaveDocument` 在真正进入写操作前调用 `maySaveDocument`，遍历所有 `FileDocumentSynchronizationVetoer`；任一返回 `false` 就抛出内部 `SaveVetoException`，保存被跳过。该路径覆盖 `Ctrl+S`、`Save All`、自动保存以及构建/关闭前的保存。

我们的实现 `DocumentSaveConfirmationVetoer` 只对有效、位于本地文件系统的文档弹窗；取消时返回 `false`，文档保持未保存状态。

## 2. 新建/删除/移动/重命名/复制：`LocalFileOperationsHandler`

- 扩展点：`com.intellij.vfs.local.fileOperationsHandler`
- 接口：`com.intellij.openapi.vfs.LocalFileOperationsHandler`
- 方法：`createFile`、`createDirectory`、`delete`、`move`、`rename`、`copy`

依据：`LocalFileSystemBase` 在执行磁盘操作前调用所有已注册的 `LocalFileOperationsHandler`：

- 返回 `false`（`copy` 返回 `null`）：由平台核心逻辑执行原本的磁盘操作；
- 返回 `true` / 非空 `File`：处理器声称已经完成操作，平台跳过核心逻辑；
- 抛出 `IOException`：直接中止本次 VFS 操作，调用方不会继续处理 VFS 事件。

因此，确认通过时返回 `false`/`null` 让平台照常写入；取消时抛出 `WriteCancelledException`（`IOException` 子类）。这样磁盘与 VFS 快照保持一致，不会出现“磁盘没变、VFS 却认为成功”的中间状态。

## 3. 为什么没有拦截直接 VFS 内容写入

目标场景包括插件直接调用 `VirtualFile.setBinaryContent()` 或 `getOutputStream()` 写入内容。我们检查并实测了以下方案，结论是 **IntelliJ Platform 2026.1.3 没有提供公开、可靠的 veto 入口**：

- `VirtualFileManagerListener` 在 2026.1.3 只有 `beforeRefreshStart` / `afterRefreshFinish`，没有 `beforeVFileEvent`。
- `VirtualFileListener.beforeContentsChange`、`BulkFileListener.before` 是通知型监听器。实际测试中，从 `BulkFileListener.before` 抛出 `ProcessCanceledException` 或自定义运行时异常，会被 `MessageBusImplKt.invokeListener` 捕获并记录日志，**VFS 写入仍会继续落盘**。
- `AsyncFileListener` 在事件发生后执行，无法阻止写入。
- `FileDocumentSynchronizationVetoer` 只覆盖 `FileDocumentManager` 的文档保存路径，不覆盖直接调用 VFS 的写入。

为了避免“看似拦截、实际仍写入”的假保护，本插件不注册 `BulkFileListener` 拦截内容写入，并在 README 中明确列为未覆盖范围。如果后续 IDEA 版本提供公开的内容写入 veto API，可在此处补充。

## 4. 设置、开关与界面

- 设置持久化：应用级 `PersistentStateComponent`，`@Storage("writeConfirmation.xml")`，默认 `enabled = true`。
- 设置页：`com.intellij.applicationConfigurable`，`parentId="tools"`，显示名“文件写入确认”。
- 快捷开关：`ToggleAction` 加入 `ToolsMenu`；切换后通过注册的 `notificationGroup` 发送气泡通知。
- 确认框：`DialogWrapper`；通过 `myCancelAction` 的 `DefaultAction` / `FocusedAction` 属性把默认按钮和初始焦点设为“取消”。
- 重入保护：`WriteConfirmationService` 用 `AtomicBoolean` 防止弹窗期间嵌套写入再次弹窗；嵌套请求直接取消。

## 5. 测试策略

- 使用 `HeavyPlatformTestCase`（真实本地文件系统 + 真实项目），而不是默认的 `BasePlatformTestCase`（内存 `TempFileSystem`，不会触发 `LocalFileOperationsHandler`）。
- 测试注入 `ConfirmationDecisionProvider`，分别验证“确认”和“取消”两条路径，并断言磁盘内容、VFS 节点状态和实际记录的 `WriteOperation`。
- 验证一次文档保存只触发一次 `SAVE_DOCUMENT` 确认，不额外触发其他确认。
- 额外验证扩展注册、嵌套确认取消、对话框默认按钮/焦点。

## 6. 环境与版本

- IntelliJ IDEA 2026.1.3，build `IU-261.25134.95`
- JBR / JDK 25.0.3
- Gradle 9.7.1
- IntelliJ Platform Gradle Plugin 2.20.1
- JUnit 4.13.2

## 7. 参考链接

- <https://plugins.jetbrains.com/docs/intellij/virtual-file-system.html>
- <https://plugins.jetbrains.com/docs/intellij/virtual-file.html>
- <https://plugins.jetbrains.com/docs/intellij/plugin-listeners.html>
- <https://plugins.jetbrains.com/docs/intellij/settings-guide.html>
- <https://plugins.jetbrains.com/docs/intellij/persisting-state-of-components.html>
- <https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html>
- <https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html>
- <https://github.com/JetBrains/intellij-platform-plugin-template>
- <https://sources.debian.org/src/intellij-community-idea/183.5153.4-3/platform/platform-api/src/com/intellij/openapi/vfs/LocalFileOperationsHandler.java/>
- <https://sources.debian.org/src/intellij-community-idea/183.5153.4-6/platform/platform-api/src/com/intellij/openapi/fileEditor/FileDocumentSynchronizationVetoer.java/>
- <https://intellij-support.jetbrains.com/hc/en-us/community/posts/206790805--IDEA-7-VirtualFileListener-before-methods-invoked-to-late>
- <https://intellij-support.jetbrains.com/hc/en-us/community/posts/206790685-Can-you-tie-into-the-file-save-logic>
