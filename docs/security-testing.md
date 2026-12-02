# Security testing

## Scope and method
- Tool: OWASP ZAP (docker image `ghcr.io/zaproxy/zaproxy:stable`), DAST against the local Toolshop API only.
- Scan: `zap-api-scan.py` in safe mode (`-S`, passive checks only) using the app's own OpenAPI definition (57 paths).
- The definition's server list was replaced with the local address so the scan could never reach the public deployment.
- Unauthenticated run. Protected endpoints answered 401, so authenticated behaviour was not covered.
- Result: 117 checks passed, 5 warnings, 0 failures.

## Findings
| # | Finding | Status | Notes |
|---|---------|--------|-------|
| 1 | `GET /products/{id}/related` returns 500 for a non-existent id (expected 404) | Confirmed, reproduced with curl | `/products/{id}` correctly returns 404 for the same id. Error-handling bug. |
| 2 | 500 responses on `/categories`, `/products`, `/users/refresh` under ZAP-generated requests | Not yet investigated | Plain GET requests return 200. |
| 3 | `X-Content-Type-Options` header missing (12 responses) | Reported by ZAP | Low severity, server configuration. |
| 4 | Cross-domain (CORS) misconfiguration (14 responses) | Reported by ZAP, headers not verified by me | Low risk for a public practice API, would matter with sensitive data or cookies. |
| 5 | Unexpected Content-Type on `/sales-stream` | Likely false positive | Streaming endpoint, not JSON. |

## Limitations
- The UI scan (port 4200) was not valid: the server answered 403 to requests with a `host.docker.internal` Host header, so almost nothing was crawled. UI scanning is not claimed.
- Safe mode still calls every endpoint once, so the scan created records in the local database (re-seed afterwards).
- Automated scanning does not find business-logic flaws (for example access to another user's order). Those need dedicated API tests.
