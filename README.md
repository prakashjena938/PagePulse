# Page Pulse

A small web tool that audits any URL and returns a report: HTTP status, response time,
page title, meta description, H1 count, images missing alt text, and approximate word count.

Built for the **Digital Heroes SDE internship task** (Role 03/16).

Live demo: `<add your deployed URL here>`
GitHub repo: `<add your repo URL here>`

---

## Stack

- Java 17, Spring Boot 3.3 (Spring Web, Spring Validation)
- [Jsoup](https://jsoup.org/) for fetching and parsing HTML
- Plain HTML/CSS/JS frontend served as a Spring Boot static resource (no build step, no framework — kept intentionally simple for a tool this size)
- JUnit 5 for tests

## Running it locally

Requirements: Java 17+ and Maven (or use the included `./mvnw` wrapper if you add one).

```bash
mvn spring-boot:run
```

Then open **http://localhost:8080** in a browser. The frontend is served automatically
from `src/main/resources/static/index.html`.

To just run the backend and hit it with curl/Postman:

```bash
curl -X POST http://localhost:8080/api/audit \
  -H "Content-Type: application/json" \
  -d '{"url": "https://example.com"}'
```

## Running the tests

```bash
mvn test
```

---

## API Contract

### `POST /api/audit`

Audits the given URL and returns a report.

**Request body**

```json
{
  "url": "https://example.com"
}
```

`url` is required and non-blank. A bare domain like `example.com` is accepted — it's
normalized to `https://example.com` automatically.

**Success response — `200 OK`**

```json
{
  "url": "https://example.com/",
  "httpStatus": 200,
  "responseTimeMs": 184,
  "pageTitle": "Example Domain",
  "metaDescription": "(no meta description found)",
  "h1Count": 1,
  "imagesMissingAlt": 0,
  "totalImages": 0,
  "approximateWordCount": 28
}
```

**Error responses**

All errors return a consistent shape:

```json
{
  "error": "INVALID_URL",
  "message": "Not a valid URL: not-a-real-url",
  "timestamp": "2026-07-25T10:15:00Z"
}
```

| HTTP status | `error` code | When it happens |
|---|---|---|
| 400 | `INVALID_URL` | URL is blank, malformed, or has no host |
| 400 | `VALIDATION_ERROR` | Request body failed bean validation |
| 422 | `UNSUPPORTED_CONTENT_TYPE` | Target URL returned something that isn't HTML (PDF, image, JSON API, etc.) |
| 502 | `FETCH_FAILED` | Could not reach the target: timeout, DNS failure, connection refused |
| 500 | `INTERNAL_ERROR` | Anything unexpected — a safety net, not something normal usage should hit |

### `GET /api/health`

Returns `200 OK` with body `OK`. Used for deployment health checks.

---

## Design decisions

**1. Validate and normalize the URL before touching Jsoup, rather than letting Jsoup's
own exceptions bubble up.**
Jsoup throws generic `IllegalArgumentException`s for malformed input that don't
distinguish "this isn't a URL" from "this URL is unreachable." Doing our own validation
first — including defaulting to `https://` when no scheme is given, since that's what a
person typing a bare domain almost always means — lets every error case return a
specific, useful message instead of a generic 400.

**2. Used `ignoreHttpErrors(true)` and treated 4xx/5xx as a valid report rather than an exception.**
A 404 or 500 from the *target* site is data the caller of this tool wants to see
(that's the whole point of an auditor), not a failure of the audit itself. Reserving
exceptions for cases where we genuinely couldn't complete the audit (bad URL, timeout,
non-HTML, unreachable host) keeps the semantics of "error" honest: it means the audit
failed, not that the audited page happens to be broken.

**3. Counted an empty `alt=""` as "missing" alt text, not just a fully absent attribute.**
Strictly, `alt=""` is valid HTML for a decorative image that should be skipped by screen
readers. But an automated tool can't tell the difference between "deliberately marked
decorative" and "someone left it empty by accident," and in practice the second is far
more common. Flagging both and letting a human confirm intent is safer than silently
undercounting real accessibility gaps.

---

## What I'd change with another day

See the Loom walkthrough — briefly: I'd add a simple in-memory cache (same URL audited
twice within a minute shouldn't re-fetch), and move the frontend's inline `<script>`
into a separate file now that it's grown past a trivial size.

---

## AI usage disclosure

<!-- Fill this in per the task kit's instructions: where you used AI (e.g. Claude to
scaffold the Spring Boot structure and exception handling pattern) and what you changed
afterward (e.g. adjusted the alt-text logic, timeout value, or added your own test
cases). Keep it to one short paragraph, in your own words. -->
