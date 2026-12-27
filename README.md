# Write Guard（文件写入确认）

一个本地 IntelliJ IDEA 插件：在 IDEA 执行文件写入前额外弹出一次确认对话框，并可随时开启或关闭。默认开启，确认框的默认按钮和初始焦点都在 **取消** 上。

- 插件 ID：`dev.local.writeguard`
- 版本：`1.0.0`
- 目标 IDE：IntelliJ IDEA 2026.1+（`since-build=261`），已在 IntelliJ IDEA 2026.1.3（`IU-261.25134.95`）验证

## 功能

| 场景 | 行为 |
| --- | --- |
| 编辑器文档保存（`Ctrl+S`、Save All、自动保存、构建/关闭前的保存等） | 写入前弹出确认；取消后文档保持未保存（脏）状态，磁盘内容不变 |
| 新建文件 / 新建目录 | 创建前确认；取消后磁盘和 VFS 都不会出现新节点 |
| 删除文件 / 目录 | 删除前确认；删除目录时一次确认覆盖整个目录 |
| 移动 / 重命名 / 复制 | 操作前确认；取消后原文件保持不变，VFS 状态一致 |
| 开关 | `设置 | 工具 | 文件写入确认` 复选框，或菜单 `工具 | 文件写入确认` 勾选动作 |
| 状态持久化 | 应用级设置保存在 `writeConfirmation.xml`，默认开启 |

补充说明：

- 确认框会显示操作类型、目标路径和必要的说明（例如移动目标、复制来源）；关闭窗口等同取消。
- 如果一次 Save All 涉及多个未保存文档，会按文档逐个确认。
- 弹窗期间触发的嵌套写入请求无法再次弹窗，会出于安全考虑直接取消，避免绕过确认。
- 取消新建/删除/移动/重命名/复制时，插件会抛出 `WriteCancelledException`（`IOException` 子类）中止 VFS 操作。部分 IDEA 动作可能因此显示操作未完成/失败的提示，这是平台对 `IOException` 的正常处理。

## 覆盖边界

**已覆盖**：经过 `FileDocumentManager` 的编辑器文档保存，以及本地文件系统上通过 IDEA VFS 执行的新建、删除、移动、重命名、复制。

**未覆盖**：

- 终端、外部构建工具（Gradle/Maven 等）、Git 命令、操作系统或其他程序直接写入磁盘的操作；它们不经过 IDEA 的写入链路。
- 不经过 `FileDocumentManager` 的底层 VFS 内容写入，例如插件直接调用 `VirtualFile.setBinaryContent()` / `getOutputStream()`，或某些二进制/图片编辑器绕过文档保存接口写入内容。
- 修改权限、时间戳等元数据操作。
- 非本地文件系统（如内存 `LightVirtualFile`、jar 内文件、HTTP 文件系统等）的保存。

为什么底层 VFS 内容写入没有纳入：IntelliJ Platform 没有为这类写入提供公开的 veto API。实测在 `BulkFileListener.before` 中抛出异常会被消息总线捕获并记录，写入仍会继续；为了避免“看起来拦截了、实际没拦住”，本插件不声称覆盖此类写入。详细调研记录见 [docs/API_NOTES.md](docs/API_NOTES.md)。

## 安装与使用

1. 构建插件包：

   ```powershell
   gradle buildPlugin
   ```

   产物：`build/distributions/write-guard-1.0.0.zip`

2. 在 IDEA 中打开 `设置 | 插件`，点击齿轮菜单 → **从磁盘安装插件…**，选择上面的 ZIP，按提示重启 IDE。
3. 开关位置：
   - `设置 | 工具 | 文件写入确认`
   - 菜单 `工具 | 文件写入确认`（勾选表示开启）
4. 开启后，执行保存、新建、删除、移动、重命名或复制时，会先出现“确认文件写入”对话框；点击“确认写入”才会真正写入，点击“取消”或关闭窗口会中止本次操作。

## 构建与测试

环境要求：

- JDK 25（`build.gradle.kts` 中的 Java toolchain）
- Gradle 9.x（本项目使用 Gradle 9.7.1）
- 本机 IntelliJ IDEA 2026.1.3；`gradle.properties` 中的 `ideaLocalPath` 默认指向 `D:/Idea/IntelliJ IDEA 2026.1.3`。换机器时修改该属性，或设置 `IDEA_HOME` 环境变量；两者都不存在时会通过 IntelliJ Platform Gradle Plugin 解析 `intellijIdea("2026.1.3")`。

常用命令：

```powershell
gradle test          # 运行 IntelliJ Platform 集成测试
gradle buildPlugin   # 生成 build/distributions/write-guard-1.0.0.zip
gradle verifyPlugin  # 使用本地 IDEA 做插件兼容性验证
```

### 验证记录

- `gradle test`：11 项测试全部通过，覆盖文档保存、新建文件/目录、删除、移动、重命名、复制、开关关闭、扩展注册、嵌套确认保护和对话框默认按钮。
- `gradle verifyPlugin`：`dev.local.writeguard:1.0.0 against IU-261.25134.95: Compatible`，且可动态启停（Dynamic Plugin Eligibility）。
- 未进行人工 GUI 点击/截图验收：当前执行环境的桌面控制不可用。已通过无头测试验证对话框默认按钮/焦点、扩展点与动作注册；真实窗口中的视觉效果建议安装后人工确认一次。

## 项目结构

```text
write-guard/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── README.md
├── docs/
│   └── API_NOTES.md
└── src/
    ├── main/
    │   ├── java/dev/local/writeguard/
    │   │   ├── ConfirmationDecisionProvider.java
    │   │   ├── DocumentSaveConfirmationVetoer.java
    │   │   ├── LocalFileOperationsConfirmationHandler.java
    │   │   ├── ToggleWriteConfirmationAction.java
    │   │   ├── WriteCancelledException.java
    │   │   ├── WriteConfirmationBundle.java
    │   │   ├── WriteConfirmationDialog.java
    │   │   ├── WriteConfirmationService.java
    │   │   ├── WriteOperation.java
    │   │   └── settings/
    │   │       ├── WriteConfirmationConfigurable.java
    │   │       └── WriteConfirmationSettings.java
    │   └── resources/
    │       ├── META-INF/plugin.xml
    │       └── dev/local/writeguard/WriteConfirmationBundle.properties
    └── test/java/dev/local/writeguard/
        └── WriteGuardIntegrationTest.java
```

## 实现要点

- `DocumentSaveConfirmationVetoer`：注册到 `com.intellij.fileDocumentSynchronizationVetoer`，在 `maySaveDocument` 返回 `false` 时阻止保存。
- `LocalFileOperationsConfirmationHandler`：注册到 `com.intellij.vfs.local.fileOperationsHandler`；确认通过时返回 `false`/`null` 让平台执行原操作，取消时抛出 `IOException` 中止。
- `WriteConfirmationService`：统一处理开关、模态弹窗和重入保护；无头测试环境可注入决策提供者。
- `WriteConfirmationDialog`：`DialogWrapper` 实现，默认按钮与初始焦点设为“取消”。
- `WriteConfirmationSettings` + `WriteConfirmationConfigurable`：应用级 `PersistentStateComponent` 设置和设置页。
- `ToggleWriteConfirmationAction`：`ToolsMenu` 下的可勾选开关，切换后弹出气泡通知。

## 参考资料

- [IntelliJ Platform Plugin SDK — Virtual File System](https://plugins.jetbrains.com/docs/intellij/virtual-file-system.html)
- [IntelliJ Platform Plugin SDK — Virtual Files](https://plugins.jetbrains.com/docs/intellij/virtual-file.html)
- [IntelliJ Platform Plugin SDK — Plugin Listeners](https://plugins.jetbrains.com/docs/intellij/plugin-listeners.html)
- [IntelliJ Platform Plugin SDK — Settings Guide](https://plugins.jetbrains.com/docs/intellij/settings-guide.html)
- [IntelliJ Platform Plugin SDK — Persisting State of Components](https://plugins.jetbrains.com/docs/intellij/persisting-state-of-components.html)
- [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html)
- [IntelliJ Platform Gradle Plugin — Dependencies Extension](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html)
- [IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template)
- [LocalFileOperationsHandler 源码](https://sources.debian.org/src/intellij-community-idea/183.5153.4-3/platform/platform-api/src/com/intellij/openapi/vfs/LocalFileOperationsHandler.java/)
- [FileDocumentSynchronizationVetoer 源码](https://sources.debian.org/src/intellij-community-idea/183.5153.4-6/platform/platform-api/src/com/intellij/openapi/fileEditor/FileDocumentSynchronizationVetoer.java/)
- [JetBrains 社区：VFS before 事件与 LocalFileOperationsHandler](https://intellij-support.jetbrains.com/hc/en-us/community/posts/206790805--IDEA-7-VirtualFileListener-before-methods-invoked-to-late)
- [JetBrains 社区：文档保存拦截与 Vetoer](https://intellij-support.jetbrains.com/hc/en-us/community/posts/206790685-Can-you-tie-into-the-file-save-logic)
