# AI chatbot AI-01–04

## Contract

`POST /api/v1/chatbot/chat` requires CUSTOMER authentication. Existing `message`
(required, <=2000 chars) and `history` (<=10 messages) remain supported.

Optional request fields: `bookingDraft`, `action` (`SELECT_COURT`, `CANCEL`,
`SUPPORT`), `courtId` (required for SELECT_COURT). A draft contains:

```json
{"type":"SINGLE","courtId":2,"bookingDate":"2030-12-10","startTime":"17:00","endTime":"18:00"}
```

For RECURRING use `startDate`, `endDate`, `daysOfWeek` instead of `bookingDate`.
Weekdays: MON,TUE,WES,THU,FRI,SAT,SUN (existing backend spelling).
The chat tool updates only supplied fields; null clears a field; `cancel:true`
clears the draft. Changing type resets the old fields. All client drafts are
untrusted intent, not reservations. Complete drafts are checked through existing
business services on every response. No chatbot tool creates or pays a booking.

Response retains `reply`, `courts` and adds `bookingDraft`, `bookingPreview`
(`status`: COLLECTING/READY/CONFLICT, `missingFields`, `message`, `details`),
`actions`, `supportHandoff`. Old clients may ignore these fields.
Single preview details contain the verified court and price; recurring details
contain `totalSessions`, `discountPercent`, `totalPrice`, `conflicts`.

`GET /api/v1/chatbot/support` requires CUSTOMER and does not call the AI.
It returns `status` (AVAILABLE/UNAVAILABLE), `reason`, nullable `email`, `phone`.
Optional environment variables:

```dotenv
CHATBOT_SUPPORT_EMAIL=
CHATBOT_SUPPORT_PHONE=
```

Empty or invalid contact values are omitted. Placeholder phone 0900188XXX is
invalid. CTA links only open email/phone apps; no message is sent by the backend.

## Frontend handoff

Customer selects a court from verified cards, reviews the structured summary,
and clicks Continue. SINGLE goes to court detail; RECURRING goes to the existing
recurring form. Router state and a separate per-user sessionStorage draft carry
intent for 30 minutes. Logout, new conversation and successful creation clear
chatbot drafts, independently from the existing pending-booking storage.

The destination reloads availability/pricing or recurring preview. A partially
occupied interval is never partially selected. Form edits invalidate preview;
late responses cannot overwrite newer dates/choices. Only existing form submit
buttons create bookings. A recurring conflict can open the form for editing,
but cannot enable booking confirmation.

## Catalog behavior

searchActiveServices reads ServiceCatalogService and returns only ACTIVE items.
The existing OUT_OF_STOCK status is excluded. Quantity is not tracked; even an
ACTIVE item is returned with UNKNOWN stock quantity and cannot promise inventory.
searchActiveDiscounts returns ACTIVE recurring duration thresholds, not promo
codes. Actual discount eligibility and totals are computed by recurring preview.

## Repeatable validation

From app/backend:

```powershell
.\mvnw.cmd '-Dtest=BookingDraftServiceTest,RecurringChatbotDraftTest,ChatbotCatalogServiceTest,ChatbotSupportAndFlowTest,ChatbotSecurityTest' test
```

From repo root:

```powershell
node --test --test-isolation=none app/Frontend/src/utils/chatbotBookingDraft.test.mjs
```

From app/Frontend: `npm run build`.

The backend tests use a mocked provider and mocked business services; the MVC
security test uses the real security chain. They do not prove live model behavior,
database contents or browser rendering. Live smoke requests below require a
running backend and a CUSTOMER access token (do not put tokens in Git):

```powershell
$env:CHATBOT_TEST_URL='http://localhost:8081'
$env:CHATBOT_TEST_TOKEN='<customer access token>'
node scripts/chatbot-smoke.mjs
```

This smoke script only exercises support and cancel, so it does not create bookings
or spend AI tokens. Set CHATBOT_TEST_COURT and CHATBOT_TEST_DATE to additionally
check a structured 17–18h draft against the live database without calling AI.

## Live model/browser acceptance (record separately)

Not established by the automated mocked-provider tests. Run these with future
dates relative to Vietnam time, using the real configured provider:

1. “Ngày [date], sân nào trống 5–6 giờ chiều?” → actual court cards at 17–18h.
   Choose Sân 02 → review summary → Continue → both half-hour slots selected.
2. “Đổi thành 18–19h”; ensure preview and destination use the changed interval.
3. “5–6 giờ” → ask morning/evening, do not assume. “Mai” → Vietnam tomorrow.
4. “Đặt cố định thứ 2, thứ 4, 17–18h” → ask start/end dates and court;
   summary and form preserve all supplied fields and use existing WES mapping.
5. Introduce a booking conflict after chat preview; the destination must reload,
   show conflict and prevent partial single selection or recurring confirmation.
6. Ask services/discounts; compare to DB. No inactive offers or invented stock.
7. Ask an unknown policy → structured staff contact. Ask staff directly → no AI.
8. Simulate AI outage → retry error plus support CTA via independent endpoint.
9. Reload the destination, edit fields, navigate back, expire draft, logout/login
   as another account: no stale draft/preview should be applied or overwrite edits.
10. Confirm no new booking row exists until the customer submits the booking form.

## Validation recorded for this implementation

- 2026-12-10: 26 backend tests passed across the five new chatbot test classes
  plus GuestCourtAndBookingSecurityTest, PricingTest and RecurringBookingTest.
- Four Node frontend utility tests passed (slot coverage, storage isolation/TTL,
  weekday handoff, router draft invalidation after logout/reset).
- ESLint passed for changed chatbot components, booking forms, draft/weekday
  utilities and AppRoutes; Vite production build passed with the existing large
  chunk warning.
- Live API smoke, real-provider conversations and browser acceptance were not run.
  These require a running backend/database and a customer session; the automated
  results above must not be presented as evidence for live model understanding.
