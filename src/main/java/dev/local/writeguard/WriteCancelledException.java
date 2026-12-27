package dev.local.writeguard;

import java.io.IOException;

/**
 * 用户取消文件写入时抛出的异常。
 *
 * <p>VFS 的 {@code LocalFileOperationsHandler} 只有抛出 {@link IOException} 才能阻止后续 VFS 事件，
 * 从而避免磁盘没有变化、VFS 快照却认为操作成功的不一致状态。</p>
 */
public final class WriteCancelledException extends IOException {
    public WriteCancelledException() {
        super("已取消文件写入操作");
    }
}
