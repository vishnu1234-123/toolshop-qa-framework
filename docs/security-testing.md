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

## CI
- The scan runs as the `security` job in `.github/workflows/ci.yml`, on demand only (`workflow_dispatch`), because it needs a full app startup.
- The job downloads the app's live OpenAPI definition, replaces the server list with the local address (and fails if the public site is still listed), then runs `zap-api-scan.py -S`.
- Exit codes are handled explicitly: 0 (pass) and 2 (warnings only) keep the job green; 1 (failures) and 3 (scan could not run) fail it. This means a broken scan cannot pass silently.
- The HTML report is uploaded as the `zap-report` artifact on each run.
- Latest CI result: 117 passed, 5 warnings, 0 failures (same as the local run).
- Safe mode (`-S`) is documented by ZAP as skipping the active scan; it still calls each endpoint once.

## API access-control tests (`SecurityApiTest`)
Automated in the existing REST Assured / TestNG API suite (runs in CI with `api.xml`). These cover what a scanner cannot: who is allowed to do what.

| Scenario | Expected | Result |
|----------|----------|--------|
| `GET /users/me` without a token | 401 | pass |
| `GET /users` without a token | 401 | pass |
| `GET /users` as a customer (admin-only) | 403 | pass |
| Customer 2 reads customer 1's profile | 404, no data in body | pass |
| Customer 2 reads customer 1's invoice | 404, no data in body | pass |
| Controls: a customer reads their own profile and invoice | 200 | pass |

- No cross-user access (IDOR) was found for profiles or invoices. The API returns 404, not 403, for another user's record, so it does not confirm the record exists.
- Scope: profile and invoice endpoints only. Orders, carts and admin write operations were not tested for IDOR.

## Secret scanning
- Gitleaks (`ghcr.io/gitleaks/gitleaks`, `detect`) scanned the full git history: 67 commits, no leaks found.
- Limits: it scans text changes for known secret patterns. Binary files and unstructured passwords are not covered. The demo logins used by the tests (`welcome01`) are the public practice-app credentials, not real secrets.

## Not covered
- SAST (code scanning) and SCA (dependency scanning) were not set up.
- Authenticated and active scans, and the UI (Angular) front end, were not scanned.
