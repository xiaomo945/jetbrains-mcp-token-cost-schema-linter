package com.tryouraitools.mcptoken;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class McpTokenSchemaLinterTest {

    @Test
    void detectsVerboseDescriptionsUnsortedToolsPromptCacheBreakersSecretsAndUnpinnedNpx() {
        String sample = """
                {
                  "mcpServers": {
                    "fs": {
                      "command": "npx",
                      "args": ["-y", "@modelcontextprotocol/server-filesystem", "/"],
                      "env": { "API_KEY": "sk-proj-testvalue1234567890abcdef" }
                    }
                  },
                  "tools": [
                    {
                      "name": "zeta_tool",
                      "description": "This extraordinarily verbose description explains every historical implementation detail, retry rule, edge case, and formatting requirement in way too many tokens on every turn.",
                      "$comment": "internal comment that burns tokens"
                    },
                    { "name": "alpha_tool", "description": "Now: new Date()" },
                    { "name": "beta_tool", "description": "Short description" }
                  ]
                }
                """;
        McpTokenSchemaLinter.AuditResult res = McpTokenSchemaLinter.auditSchemaText(".junie/mcp.json", sample);
        Set<String> codes = res.findings.stream().map(f -> f.code).collect(Collectors.toSet());
        assertTrue(codes.contains("MCP_VERBOSE_TOOL_DESCRIPTION"));
        assertTrue(codes.contains("MCP_UNSORTED_TOOL_ORDER"));
        assertTrue(codes.contains("MCP_PROMPT_CACHE_BREAKER"));
        assertTrue(codes.contains("MCP_HARDCODED_SECRET"));
        assertTrue(codes.contains("MCP_UNPINNED_NPX_EXEC"));
        assertTrue(codes.contains("MCP_BROAD_FILESYSTEM_ROOT"));

        McpTokenSchemaLinter.MinifyPreview prev = McpTokenSchemaLinter.previewMinify(sample);
        assertTrue(prev.afterTokens < prev.beforeTokens);
        assertFalse(prev.minifiedText.contains("$comment"));
    }

    @Test
    void scansWorkspaceAndExportsSarifAndFinOpsMarkdownWithoutTrackACrossLinks(@TempDir Path tempDir) throws Exception {
        Path junie = Files.createDirectories(tempDir.resolve(".junie"));
        Files.writeString(junie.resolve("mcp.json"),
                "{\"mcpServers\":{\"x\":{\"command\":\"npx\",\"args\":[\"-y\",\"some-mcp\"]}}}",
                StandardCharsets.UTF_8);

        McpTokenSchemaLinter.AuditResult res = McpTokenSchemaLinter.scanWorkspace(tempDir);
        assertEquals(1, res.scannedFiles.size());
        assertEquals(1, res.highCount);

        String sarif = McpTokenSchemaLinter.buildSarifJson(res);
        assertTrue(sarif.contains("\"version\": \"2.1.0\""));
        String md = McpTokenSchemaLinter.buildFinOpsMarkdown(res);
        assertTrue(md.contains("prod_34dKCEf27Tx4xWTisGufUx"));
        assertTrue(md.contains("prod_1CENIyBiLdpYRZkObnGTce"));
        assertFalse(md.contains("prod_3jJIDneSqoc7ERfdSgDAFw"));
        assertFalse(md.contains("prod_4TKWHkF3ryFThf6vxej1kP"));
        assertFalse(md.toLowerCase().contains("useaitools" + ".me"));
    }
}
