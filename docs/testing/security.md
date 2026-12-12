# Security testing

Automated security tests for the backend, in `SecurityTest`
(`src/test/java/com/bonefracture/security/SecurityTest.java`). Run with
`mvn test`.

## What is tested

| Scenario | Expected | Result |
|---|---|---|
| Request without a token | 401 | pass |
| Tampered token (broken signature) | 401 | pass |
| Garbage token | 401 | pass |
| Expired token | 401 | pass |
| Patient calls an admin endpoint (`GET /api/admin/audit`) | 403 | pass |
| Administrator calls the admin endpoint | 200 | pass |
| Patient A reads patient B's analysis (`/{id}`, `/{id}/image`) | denied | pass |
| Owner reads their own analysis | 200 | pass |
| 5 wrong passwords then a login attempt | account locked (429) | pass |
| Non-image file upload | 400 | pass |
| Oversized upload mapped by the handler | 413 | pass |

Authorization is enforced three ways: `SecurityConfig` (token required for
everything except register/login and the health check), the `@RequiresRole`
aspect on admin and performance endpoints, and ownership checks inside the
analysis and appointment services.

## What was found and fixed

Two security responses returned `500 Internal Server Error` instead of a clear
status, because the exceptions were not mapped in `ApiExceptionHandler`:

- A locked account (too many failed logins) returned 500. Now mapped to
  **429 Too Many Requests**.
- An upload larger than the 25 MB limit returned 500. Now mapped to
  **413 Payload Too Large**.

Both mappings were added to `ApiExceptionHandler`.

## Known limitation

Upload type is validated by file extension only, not by content. A non-image
file renamed to `.png` passes the extension check and is rejected later by the
image reader. Content-based validation (magic bytes) is a possible follow-up.

Cross-user access to an analysis returns **404 Not Found** rather than 403, on
purpose: it does not reveal whether an analysis with that id exists.

## Not covered here

OWASP ZAP baseline scan runs against the deployed API, not in the unit test
suite; its report is attached separately once the server is live.
