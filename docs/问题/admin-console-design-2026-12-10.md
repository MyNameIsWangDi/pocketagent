# Admin Console — Design (Option A: embedded in the Go service)

Date: 2026-12-10
Owner: PocketAgent backend
Status: approved for implementation

## 1. Goal

A single web console that covers every data surface the campus social app produces:
users, content, moderation queues, campus data, canteen, market, AI usage, billing
inputs, configuration and audit. It must run on the existing single Aliyun host
(~894 MB RAM, systemd + Caddy) without adding a second process.

## 2. Why embedded (decision record)

| Option | Verdict |
| --- | --- |
| A. Go service serves static admin SPA + `/admin/api/*` JSON | **chosen** — same origin, same pgx pool, no extra process, ships with the backend |
| B. Separate React + AntD Pro app | deferred — needs Node toolchain; can consume the same `/admin/api` later without backend rework |
| C. Go html/template + HTMX | rejected for now — fastest to ship, but weak for batch operations and live charts |

The admin UI is a build-free SPA (`index.html` + `app.css` + `app.js`, vanilla JS,
no CDN). All files are embedded with `go:embed`, so deployment is a single binary.

## 3. Authentication and authorisation

- Admin identity reuses the existing `users` table: only rows with `is_admin = TRUE` may log in.
- `POST /admin/api/login` reuses the normal login path (argon2id verify + session issue),
  then rejects non-admins and revokes the freshly issued token.
- Session token is stored in an `HttpOnly` cookie scoped to `/admin` (`pa_admin`),
  and may also be passed as `Authorization: Bearer <token>` for scripting.
- Every request re-checks the session and `is_admin`, so revoking admin rights takes
  effect immediately.
- No new tables are required. `admin_audit_logs` (already present) records every write.

## 4. Information architecture

Left rail, nine sections:

1. **Overview** — totals and 7-day trend for users / posts / reports, plus queue depth.
2. **Users** — search, ban / unban, identity + school state, credit score.
3. **Content** — posts with review state, pin / feature / take down, reason recorded.
4. **Reports** — unified inbox for post / comment / dish / user reports.
5. **Identity** — student verification queue with approve / reject.
6. **Campus** — school creation requests, bound school distribution.
7. **Canteen** — canteens, dishes, review counts, hide / delete abusive dishes.
8. **Market** — second-hand listings, take down.
9. **System** — AI usage, media storage, announcements, feedback, audit log.

## 5. API surface

All endpoints return `{"ok": true, ...}`; errors return `{"ok": false, "message": "..."}`.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/admin/api/login` | account + password → cookie |
| POST | `/admin/api/logout` | revoke session |
| GET | `/admin/api/me` | current admin identity |
| GET | `/admin/api/overview` | counters + 7-day series |
| GET | `/admin/api/users?q=&filter=&page=` | paged user list |
| POST | `/admin/api/users/{id}/ban` | `{days, reason}` |
| POST | `/admin/api/users/{id}/unban` | clear ban |
| GET | `/admin/api/posts?q=&status=&page=` | paged posts |
| POST | `/admin/api/posts/{id}/action` | `{action: approve\|reject\|delete\|pin\|unpin\|feature\|unfeature, reason}` |
| GET | `/admin/api/reports?status=&type=&page=` | moderation inbox |
| POST | `/admin/api/reports/{id}/handle` | `{action: resolve\|dismiss, note, takeDown}` |
| GET | `/admin/api/identity?status=pending` | verification queue |
| POST | `/admin/api/identity/{id}/review` | `{approve, reason}` |
| GET | `/admin/api/school-requests?status=pending` | school proposals |
| POST | `/admin/api/school-requests/{id}/resolve` | `{approve, note}` |
| GET | `/admin/api/canteen/dishes?q=&status=` | dishes |
| POST | `/admin/api/canteen/dishes/{id}/status` | `{status}` |
| GET | `/admin/api/market/items?q=&status=` | listings |
| POST | `/admin/api/market/items/{id}/status` | `{status}` |
| GET | `/admin/api/announcements` / POST | list / publish |
| GET | `/admin/api/feedback?page=` | user feedback |
| GET | `/admin/api/audit?page=` | audit log |
| GET | `/admin/api/usage` | AI calls, media bytes, table sizes |

## 6. Data sources (read-only except where noted)

`users`, `posts`, `comments`, `reports`, `identity_verifications`, `schools`,
`school_requests`, `canteens`, `dishes`, `dish_reviews`, `market_items`,
`media_files`, `ai_usage`, `announcements`, `feedback`, `admin_audit_logs`.

Destructive actions never issue `DELETE` on user rows; they set state columns
(`deleted`, `review_status`, `status`, `banned_until`) so support can recover.

## 7. Audit

Every write endpoint appends to `admin_audit_logs`:
`(id, admin_uid, action, target_type, target_id, detail, created_at)`.
`detail` carries the request body minus secrets. The System page renders the log
newest-first with paging.

## 8. Deployment

- Routes are mounted under `/admin` on the existing chi router.
- `/admin/` serves the SPA; deep links fall back to `index.html`.
- No Caddy change is strictly required. Optional hardening: restrict `/admin` by IP
  in Caddy, or add basic-auth in front of it.
- Admin access is via `http://101.201.51.220/admin/`.

## 9. Phasing

- **P0 (this change)** — login, overview, users, content, reports, identity,
  school requests, canteen, market, announcements, feedback, audit, usage.
- **P1** — comment moderation, canteen canteen/floor CRUD, market order disputes,
  bulk actions, CSV export, saved filters.
- **P2** — bot / mini-program management, billing dashboards with cost attribution,
  scheduled reports pushed to the cloud, role-based permissions
  (`admin_users.role`).

## 10. Risks

- Single-admin access means a leaked token is high impact: cookies are `HttpOnly`,
  sessions are revocable, and `is_admin` is re-checked on every request.
- Large tables (`posts`, `comments`, `messages`) must stay paged; no full scans.
- The console is served by the API host, so a backend outage also takes the console
  down. Acceptable for P0; P2 can mirror it to a separate host.