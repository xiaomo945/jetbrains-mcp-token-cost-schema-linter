package com.tryouraitools.mcptoken;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

public final class CompressActiveSchemaAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        Editor editor = FileEditorManager.getInstance(project).getSelectedTextEditor();
        if (editor == null) {
            McpTokenToolWindowFactory.updateResults(project, "Open a JSON MCP or OpenAPI schema file first.", "No active editor found.");
            return;
        }
        McpTokenSchemaLinter.MinifyPreview prev = McpTokenSchemaLinter.previewMinify(editor.getDocument().getText());
        String status = String.format(
                Locale.US,
                "Minified Preview: %d -> %d tokens (-%.1f%%, est. $%.2f/mo saved per 1k Sonnet turns)",
                prev.beforeTokens, prev.afterTokens, prev.savedPercent, prev.estMonthlySonnetSavingsUsd
        );
        McpTokenToolWindowFactory.updateResults(project, status, prev.minifiedText);
    }
}
