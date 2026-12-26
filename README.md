# MCP Token Cost & Schema Linter for JetBrains IDEs

Audit **`.junie/mcp.json`**, **`mcp.json`**, **`tools.json`**, and **OpenAPI schemas** for token bloat (5,000-25,000 wasted tokens/turn), prompt-cache breakers, hardcoded secrets, and unsafe `npx -y` configs inside IntelliJ IDEA, PyCharm, WebStorm, GoLand, Rider, and JetBrains Junie (`2024.1+`, `since-build="241"`). Company card friendly: instant Creem PDF/VAT receipt for 60-second expense reimbursement.

> **100% Local Zero-Upload FinOps Linter + Free Browser Calculator & Optional Pro/Team Packs:**
> - **Free Online MCP Token Cost Calculator**: [tryouraitools.com/tools/mcp-token-calculator/](https://tryouraitools.com/tools/mcp-token-calculator/?utm_source=github&utm_medium=readme&utm_campaign=mcp_token_jb)
> - **30-Day Starter Pass ($9 one-time for 30 days, no auto-renew)**: [Get $9 Starter Pass via Creem](https://www.creem.io/product/prod_34dKCEf27Tx4xWTisGufUx)
> - **Starter Pro ($19/mo)**: [Get $19/mo Starter via Creem](https://www.creem.io/product/prod_6NCTbAQpNbz0gJk1asA9P1)
> - **Hosted SecOps & FinOps Pro ($49/mo, 15,000 live checks/mo)**: [Get $49/mo FinOps Pro via Creem](https://www.creem.io/product/prod_3jJIDneSqoc7ERfdSgDAFw)
> - **Team Monthly ($149/mo, 75,000 live checks/mo)**: [Get $149/mo Team via Creem](https://www.creem.io/product/prod_4TKWHkF3ryFThf6vxej1kP)
> - **Privacy Policy**: [tryouraitools.com/privacy](https://tryouraitools.com/privacy)

## Build & Verify
```bash
gradle test buildPlugin verifyPlugin
```
