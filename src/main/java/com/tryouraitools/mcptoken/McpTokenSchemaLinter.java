package com.tryouraitools.mcptoken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class McpTokenSchemaLinter {

    public static final String TOOLKIT_URL = "https://tryouraitools.com/tools/vibecheck-rls-claude-audit/?utm_source=jetbrains&utm_medium=marketplace&utm_campaign=mcp_token_jb";
    public static final String PASS_9_URL = "https://www.creem.io/product/prod_34dKCEf27Tx4xWTisGufUx";
    public static final String STARTER_19_URL = "https://www.creem.io/product/prod_6NCTbAQpNbz0gJk1asA9P1";
    public static final String FINOPS_PRO_49_URL = "https://www.creem.io/product/prod_3jJIDneSqoc7ERfdSgDAFw";
    public static final String TEAM_149_URL = "https://www.creem.io/product/prod_4TKWHkF3ryFThf6vxej1kP";

    public static final String MANAGER_EXPENSE_NOTE =
            "Quick FinOps request: I am using MCP Token Cost & Schema Linter inside JetBrains IDE to cut 30%-60% wasted LLM input tokens from bloated mcp.json/OpenAPI schemas and prompt-cache breakers. " +
            "Can I expense the $9/30d Starter Pass (" + PASS_9_URL + "), $19/mo Starter (" + STARTER_19_URL + "), or $49/mo FinOps Pro (" + FINOPS_PRO_49_URL + ")? " +
            "Instant PDF/VAT receipt via Creem included.";

    private static final Set<String> IGNORED_DIRS = Set.of(
            "node_modules", ".git", ".idea", ".gradle", "build", "dist", "target", "out",
            ".venv", "venv", "coverage", ".mcp-token-linter"
    );

    private static final Pattern DESC_FIELD = Pattern.compile("\"description\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern NAME_FIELD = Pattern.compile("\"name\"\\s*:\\s*\"([a-zA-Z0-9_.:/-]+)\"");
    private static final Pattern SECRET_VALUE = Pattern.compile(
            "\\b(sk-[A-Za-z0-9_-]{16,}|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|xox[baprs]-[A-Za-z0-9-]{10,}|AKIA[0-9A-Z]{16}|creem_[A-Za-z0-9_-]{12,}|Bearer\\s+[A-Za-z0-9._-]{20,})\\b"
    );
    private static final Pattern NPX_UNPINNED = Pattern.compile("\"(?:npx|uvx)\"[^\\]]*\"-y\"[^\\]]*\"([@a-zA-Z0-9_./-]+)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern BROAD_ROOT = Pattern.compile("\"(?:/|\\\\\\\\|[A-Za-z]:\\\\\\\\?|~/?)\"");
    private static final Pattern CACHE_BREAKER = Pattern.compile(
            "\\b(new\\s+Date\\s*\\(\\s*\\)|Date\\.now\\s*\\(\\s*\\)|Math\\.random\\s*\\(\\s*\\)|uuidv4\\s*\\(\\s*\\)|UUID\\.randomUUID\\s*\\(\\s*\\)|Instant\\.now\\s*\\(\\s*\\)|datetime\\.now\\s*\\(\\s*\\))",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern COMMENT_OR_EXAMPLES_LINE = Pattern.compile("(?m)^\\s*\"(?:\\$comment|examples|example)\"\\s*:[^\\n]*,?\\s*$");

    private McpTokenSchemaLinter() {}

    public static final class Finding {
        public final String code;
        public final String severity;
        public final String filePath;
        public final int line;
        public final String detail;

        public Finding(String code, String severity, String filePath, int line, String detail) {
            this.code = code;
            this.severity = severity;
            this.filePath = filePath;
            this.line = line;
            this.detail = detail;
        }
    }

    public static final class AuditResult {
        public final List<String> scannedFiles;
        public final int totalTokens;
        public final List<Finding> findings;
        public final int criticalCount;
        public final int highCount;
        public final int warnCount;

        public AuditResult(List<String> scannedFiles, int totalTokens, List<Finding> findings) {
            this.scannedFiles = scannedFiles;
            this.totalTokens = totalTokens;
            this.findings = findings;
            int c = 0, h = 0, w = 0;
            for (Finding f : findings) {
                if ("CRITICAL".equals(f.severity)) c++;
                else if ("HIGH".equals(f.severity)) h++;
                else w++;
            }
            this.criticalCount = c;
            this.highCount = h;
            this.warnCount = w;
        }
    }

    public static final class MinifyPreview {
        public final String minifiedText;
        public final int beforeTokens;
        public final int afterTokens;
        public final int savedTokens;
        public final double savedPercent;
        public final double estMonthlySonnetSavingsUsd;

        public MinifyPreview(String minifiedText, int beforeTokens, int afterTokens) {
            this.minifiedText = minifiedText;
            this.beforeTokens = beforeTokens;
            this.afterTokens = afterTokens;
            this.savedTokens = Math.max(0, beforeTokens - afterTokens);
            this.savedPercent = beforeTokens > 0 ? Math.round((this.savedTokens * 1000.0) / beforeTokens) / 10.0 : 0.0;
            this.estMonthlySonnetSavingsUsd = Math.round(((this.savedTokens * 1000.0) / 1_000_000.0) * 3.0 * 100.0) / 100.0;
        }
    }

    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) return 0;
        int punct = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ("{}[]():;,=\"'".indexOf(c) >= 0) punct++;
        }
        return Math.max(1, (int) Math.ceil((text.length() + punct * 0.35) / 4.0));
    }

    public static double sessionCostUsd(int tokens, double usdPer1M, int turns) {
        return Math.round(((tokens * (double) turns) / 1_000_000.0) * usdPer1M * 10000.0) / 10000.0;
    }

    public static boolean isTargetSchemaFile(String relPath) {
        if (relPath == null) return false;
        String norm = relPath.replace('\\', '/').toLowerCase(Locale.ROOT);
        int idx = norm.lastIndexOf('/');
        String base = idx >= 0 ? norm.substring(idx + 1) : norm;
        return base.equals("mcp.json")
                || base.equals("claude_desktop_config.json")
                || base.equals("tools.json")
                || base.equals("mcp-tools.json")
                || base.equals("openapi.json")
                || base.equals("swagger.json")
                || base.endsWith(".tools.json")
                || base.endsWith(".mcp.json")
                || norm.endsWith("/.junie/mcp.json")
                || norm.endsWith("/.cursor/mcp.json")
                || norm.endsWith("/.vscode/mcp.json");
    }

    private static int lineOf(String text, int offset) {
        int line = 1;
        int lim = Math.min(Math.max(0, offset), text.length());
        for (int i = 0; i < lim; i++) {
            if (text.charAt(i) == '\n') line++;
        }
        return line;
    }

    public static AuditResult auditSchemaText(String filePath, String text) {
        String norm = filePath == null ? "mcp.json" : filePath.replace('\\', '/');
        String src = text == null ? "" : text;
        int tokens = estimateTokens(src);
        List<Finding> findings = new ArrayList<>();

        if (tokens > 8000) {
            findings.add(new Finding("MCP_SCHEMA_TOKEN_BLOAT", "CRITICAL", norm, 1,
                    String.format(Locale.US, "Schema is ~%d tokens (~$%.3f per 50 Sonnet turns / ~$%.3f per 50 Opus turns). Split or minify tool definitions.",
                            tokens, sessionCostUsd(tokens, 3.0, 50), sessionCostUsd(tokens, 15.0, 50))));
        } else if (tokens > 4000) {
            findings.add(new Finding("MCP_SCHEMA_TOKEN_BLOAT", "HIGH", norm, 1,
                    String.format(Locale.US, "Schema exceeds 4,000-token budget (~%d tokens re-sent on every LLM turn).", tokens)));
        }

        Matcher desc = DESC_FIELD.matcher(src);
        while (desc.find()) {
            String val = desc.group(1);
            if (val.length() > 160) {
                findings.add(new Finding("MCP_VERBOSE_TOOL_DESCRIPTION", "HIGH", norm, lineOf(src, desc.start()),
                        "Verbose description (" + val.length() + " chars > 160) inflates per-turn input token cost. Compress to <=110 chars."));
            }
        }

        // Detect non-alphabetical tool ordering that breaks deterministic prompt-cache prefixes
        List<String> toolNames = new ArrayList<>();
        Matcher nm = NAME_FIELD.matcher(src);
        while (nm.find()) {
            toolNames.add(nm.group(1));
        }
        if (toolNames.size() >= 3) {
            List<String> sorted = new ArrayList<>(toolNames);
            sorted.sort(String::compareToIgnoreCase);
            if (!toolNames.equals(sorted)) {
                findings.add(new Finding("MCP_UNSORTED_TOOL_ORDER", "WARN", norm, 1,
                        "Tool definitions (" + toolNames.size() + " entries) are not deterministically sorted alphabetically; unstable ordering degrades prompt-cache hit ratios."));
            }
        }

        Matcher breaker = CACHE_BREAKER.matcher(src);
        while (breaker.find()) {
            findings.add(new Finding("MCP_PROMPT_CACHE_BREAKER", "HIGH", norm, lineOf(src, breaker.start()),
                    "Dynamic expression '" + breaker.group(1) + "' inside schema/prompt config invalidates Anthropic/OpenAI prompt caching (up to 90% cost spike)."));
        }

        Matcher sec = SECRET_VALUE.matcher(src);
        while (sec.find()) {
            String val = sec.group(1);
            String masked = val.length() > 8 ? val.substring(0, 6) + "..." : "***";
            findings.add(new Finding("MCP_HARDCODED_SECRET", "CRITICAL", norm, lineOf(src, sec.start()),
                    "Plaintext secret detected (" + masked + ") in MCP config. Move secrets to environment variables or JetBrains PasswordSafe."));
        }

        Matcher npx = NPX_UNPINNED.matcher(src);
        while (npx.find()) {
            String pkg = npx.group(1);
            if (pkg.lastIndexOf('@') <= 0) {
                findings.add(new Finding("MCP_UNPINNED_NPX_EXEC", "HIGH", norm, lineOf(src, npx.start()),
                        "Unpinned npx/uvx -y command for '" + pkg + "'. Pin an exact @version."));
            }
        }

        Matcher root = BROAD_ROOT.matcher(src);
        while (root.find()) {
            findings.add(new Finding("MCP_BROAD_FILESYSTEM_ROOT", "CRITICAL", norm, lineOf(src, root.start()),
                    "Broad filesystem root mount (" + root.group() + ") grants MCP server access to the entire drive."));
        }

        findings.sort(Comparator.comparingInt(f -> f.line));
        return new AuditResult(List.of(norm), tokens, findings);
    }

    public static MinifyPreview previewMinify(String rawSchema) {
        String src = rawSchema == null ? "" : rawSchema;
        int before = estimateTokens(src);
        String step1 = COMMENT_OR_EXAMPLES_LINE.matcher(src).replaceAll("");
        Matcher m = DESC_FIELD.matcher(step1);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String clean = m.group(1).replaceAll("\\s+", " ").trim();
            if (clean.length() > 110) {
                clean = clean.substring(0, 107).trim() + "...";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement("\"description\": \"" + clean + "\""));
        }
        m.appendTail(sb);
        String compact = sb.toString().replaceAll("(?m)^\\s*$\\r?\\n?", "");
        int after = estimateTokens(compact);
        return new MinifyPreview(compact, before, after);
    }

    public static AuditResult scanWorkspace(Path rootDir) throws IOException {
        List<String> scanned = new ArrayList<>();
        List<Finding> allFindings = new ArrayList<>();
        int totalTokens = 0;
        if (rootDir == null || !Files.exists(rootDir)) {
            return new AuditResult(scanned, 0, allFindings);
        }

        final int[] tokAcc = {0};
        Files.walkFileTree(rootDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(rootDir) && IGNORED_DIRS.contains(dir.getFileName().toString())) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (scanned.size() >= 250) return FileVisitResult.TERMINATE;
                String rel = rootDir.relativize(file).toString().replace('\\', '/');
                if (isTargetSchemaFile(rel) && attrs.size() <= 2_000_000L) {
                    try {
                        String text = Files.readString(file, StandardCharsets.UTF_8);
                        AuditResult r = auditSchemaText(rel, text);
                        scanned.add(rel);
                        tokAcc[0] += r.totalTokens;
                        allFindings.addAll(r.findings);
                    } catch (IOException ignored) {
                        // Skip unreadable files
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        });
        totalTokens = tokAcc[0];
        return new AuditResult(scanned, totalTokens, allFindings);
    }

    public static String buildFinOpsMarkdown(AuditResult res) {
        StringBuilder sb = new StringBuilder();
        sb.append("# MCP Token Cost & Schema FinOps Audit Report\n\n");
        sb.append("- **Schemas Audited**: ").append(res.scannedFiles.size()).append("\n");
        sb.append("- **Total Estimated Tokens**: ").append(res.totalTokens).append("\n");
        sb.append(String.format(Locale.US, "- **50-Turn Input Cost**: Claude Sonnet ~$%.4f | Claude Opus ~$%.4f | GPT-4o ~$%.4f | Gemini 2.5 Pro ~$%.4f\n",
                sessionCostUsd(res.totalTokens, 3.0, 50),
                sessionCostUsd(res.totalTokens, 15.0, 50),
                sessionCostUsd(res.totalTokens, 2.5, 50),
                sessionCostUsd(res.totalTokens, 1.25, 50)));
        sb.append("- **Findings**: ")
                .append(res.criticalCount).append(" CRITICAL | ")
                .append(res.highCount).append(" HIGH | ")
                .append(res.warnCount).append(" WARN\n\n");
        if (res.findings.isEmpty()) {
            sb.append("No MCP token bloat, prompt-cache breakers, or security violations detected.\n");
        } else {
            sb.append("## Findings\n\n");
            for (Finding f : res.findings) {
                sb.append("- **[").append(f.severity).append("]** `")
                        .append(f.filePath).append(":").append(f.line).append("` `")
                        .append(f.code).append("`: ").append(f.detail).append("\n");
            }
        }
        sb.append("\n---\n");
        sb.append("- **30-Day Starter Pass ($9 one-time, instant PDF/VAT receipt)**: ").append(PASS_9_URL).append("\n");
        sb.append("- **Starter Pro ($19/mo)**: ").append(STARTER_19_URL).append("\n");
        sb.append("- **Hosted SecOps & FinOps Pro ($49/mo, 15k live checks)**: ").append(FINOPS_PRO_49_URL).append("\n");
        sb.append("- **Team Monthly ($149/mo, 75k live checks)**: ").append(TEAM_149_URL).append("\n");
        return sb.toString();
    }

    public static String buildSarifJson(AuditResult res) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"version\": \"2.1.0\",\n");
        sb.append("  \"$schema\": \"https://json.schemastore.org/sarif-2.1.0.json\",\n");
        sb.append("  \"runs\": [{\n    \"tool\": { \"driver\": { \"name\": \"MCP Token Cost & Schema Linter\", \"informationUri\": \"")
                .append(jsonEscape(TOOLKIT_URL)).append("\" } },\n");
        sb.append("    \"results\": [\n");
        for (int i = 0; i < res.findings.size(); i++) {
            Finding f = res.findings.get(i);
            String level = "CRITICAL".equals(f.severity) ? "error" : ("HIGH".equals(f.severity) ? "warning" : "note");
            sb.append("      { \"ruleId\": \"").append(jsonEscape(f.code))
                    .append("\", \"level\": \"").append(level)
                    .append("\", \"message\": { \"text\": \"").append(jsonEscape(f.detail))
                    .append("\" }, \"locations\": [{ \"physicalLocation\": { \"artifactLocation\": { \"uri\": \"")
                    .append(jsonEscape(f.filePath)).append("\" }, \"region\": { \"startLine\": ")
                    .append(Math.max(1, f.line)).append(" } } }] }")
                    .append(i + 1 < res.findings.size() ? "," : "").append("\n");
        }
        sb.append("    ]\n  }]\n}\n");
        return sb.toString();
    }

    public static String jsonEscape(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }
}
