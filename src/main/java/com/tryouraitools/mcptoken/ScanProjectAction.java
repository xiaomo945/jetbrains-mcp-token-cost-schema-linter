package com.tryouraitools.mcptoken;

import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;

public final class ScanProjectAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null || project.getBasePath() == null) return;
        Path root = Path.of(project.getBasePath());

        ProgressManager.getInstance().run(new Task.Backgroundable(project, "Auditing MCP & OpenAPI token cost locally", false) {
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                try {
                    McpTokenSchemaLinter.AuditResult res = McpTokenSchemaLinter.scanWorkspace(root);
                    String status = String.format(
                            "Audited %d schema(s) (~%d tokens): %d Critical, %d High, %d Warn",
                            res.scannedFiles.size(), res.totalTokens, res.criticalCount, res.highCount, res.warnCount
                    );
                    String md = McpTokenSchemaLinter.buildFinOpsMarkdown(res);
                    ApplicationManager.getApplication().invokeLater(() -> {
                        McpTokenToolWindowFactory.updateResults(project, status, md);
                        if (res.criticalCount > 0 || res.highCount > 0) {
                            NotificationGroupManager.getInstance()
                                    .getNotificationGroup("MCP Token Linter")
                                    .createNotification("MCP Token Bloat / Security Alerts", status, NotificationType.WARNING)
                                    .notify(project);
                        }
                    });
                } catch (Exception ex) {
                    ApplicationManager.getApplication().invokeLater(() ->
                            McpTokenToolWindowFactory.updateResults(project, "Audit error: " + ex.getMessage(), ex.toString()));
                }
            }
        });
    }
}
