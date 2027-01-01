# MCP Token Cost & Schema Linter for JetBrains IDEs

Audit **`.junie/mcp.json`**, **`mcp.json`**, **`tools.json`**, and **OpenAPI schemas** for token bloat (5,000-25,000 wasted tokens/turn), prompt-cache breakers, hardcoded secrets, and unsafe `npx -y` configs inside IntelliJ IDEA, PyCharm, WebStorm, GoLand, Rider, and JetBrains Junie (`2024.1+`, `since-build="241"`). Company card friendly: instant Creem PDF/VAT receipt for 60-second expense reimbursement.

> **100% Local Zero-Upload FinOps Linter + Optional Hosted MCP Plans (2 free calls/day per IP):**
> - **Free Online MCP Token Cost Calculator**: [tryouraitools.com/tools/mcp-token-calculator/](https://tryouraitools.com/tools/mcp-token-calculator/?utm_source=github&utm_medium=readme&utm_campaign=mcp_token_jb)
> - **30-Day Solo Pass ($9 one-time for 30 days, 1,000 live calls, zero auto-renew)**: [Get $9 Solo Pass via Creem](https://www.creem.io/product/prod_34dKCEf27Tx4xWTisGufUx)
> - **90-Day Team Pass ($49 one-time for 90 days, up to 5 devs, 15,000 live calls, zero auto-renew, shared across 5 gateways)**: [Get $49 Team Pass via Creem](https://www.creem.io/product/prod_1CENIyBiLdpYRZkObnGTce)
> - **Starter Pro ($19/mo, cancel anytime)**: [Get $19/mo Starter via Creem](https://www.creem.io/product/prod_6NCTbAQpNbz0gJk1asA9P1)
> - **Privacy Policy**: [tryouraitools.com/privacy](https://tryouraitools.com/privacy)

## Build & Verify
```bash
gradle test buildPlugin verifyPlugin
```

## Companion IDE Editions

- **VS Code Marketplace**: [Install flyinghippo.mcp-token-cost-schema-linter](https://marketplace.visualstudio.com/items?itemName=flyinghippo.mcp-token-cost-schema-linter)
- **Open VSX (Cursor / Windsurf / VSCodium)**: [Install flyinghippo.mcp-token-cost-schema-linter](https://open-vsx.org/extension/flyinghippo/mcp-token-cost-schema-linter)
