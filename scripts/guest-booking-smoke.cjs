// Run from app/Frontend after npm run build. Requires Chrome and playwright-core on NODE_PATH.
// All API calls are intercepted. No credentials, live bookings or AI calls are used.
const { chromium } = require("playwright-core");
const assert = require("node:assert/strict");
(async () => {
  const browser = await chromium.launch({ channel: "chrome", headless: true });
  try {
    for (const scenario of [
      "SINGLE",
      "RECURRING",
      "SINGLE_CONFLICT",
      "RECURRING_CONFLICT",
    ]) {
      const page = await browser.newPage();
      page.setDefaultTimeout(3500);
      page.on("pageerror", (e) => console.log(e.message));
      page.on("dialog", async (d) => {
        console.log(d.message());
        await d.dismiss();
      });
      const conflict = scenario.endsWith("_CONFLICT"),
        type = scenario.split("_")[0];
      const single = type === "SINGLE";
      const draft = {
        type,
        courtId: 2,
        startTime: "17:00",
        endTime: "18:00",
        ...(single
          ? { bookingDate: "2030-01-02" }
          : {
              startDate: "2030-01-01",
              endDate: "2030-02-01",
              daysOfWeek: ["MON", "WED", "FRI"],
            }),
      };
      const court = {
        id: 2,
        name: "Sân 02",
        courtType: "STANDARD_OUTDOOR",
        status: "ACTIVE",
        priceNormalHour: 60000,
        pricePeakHour: 72000,
      };
      let logged = false,
        checks = 0,
        writes = 0,
        created;
      await page.route("**/*", async (r) => {
        const url = new URL(r.request().url()),
          path = url.pathname;
        const json = (json, status = 200) => r.fulfill({ json, status });
        if (path.startsWith("/api/")) {
          if (path.endsWith("/refresh")) return json({}, 401);
          if (path.endsWith("/login")) {
            logged = true;
            return json({
              id: 8,
              role: "CUSTOMER",
              fullName: "Demo",
              token: "test",
            });
          }
          if (path.endsWith("/chat"))
            return json({
              reply: "OK",
              bookingDraft: draft,
              bookingPreview: { status: "READY" },
              courts: [],
            });
          if (path.endsWith("/courts")) return json([court]);
          if (path.endsWith("/courts/id")) return json(court);
          if (path.endsWith("/availability")) {
            if (logged) checks++;
            return json({
              slots: ["17:00:00", "17:30:00"].map((startTime, i) => ({
                startTime,
                endTime: i ? "18:00:00" : "17:30:00",
                price: 72000,
                status: logged && conflict && i ? "BOOKED" : "AVAILABLE",
              })),
            });
          }
          if (path.endsWith("/preview")) {
            if (logged) checks++;
            return json({
              totalSessions: 12,
              totalPrice: 810000,
              discountPercent: 5,
              conflictingSlotList:
                logged && conflict
                  ? [
                      {
                        date: "2030-01-02",
                        dayOfWeek: "WEDNESDAY",
                        startTime: "17:00",
                        endTime: "18:00",
                      },
                    ]
                  : [],
            });
          }
          if (r.request().method() === "POST") {
            writes++;
            created = { path, body: r.request().postDataJSON() };
            return json({
              id: 123,
              recurringBookingId: 123,
              totalAmount: 72000,
              bookingCode: "TEST",
            });
          }
          return json({}, 400);
        }
        if (url.host !== "localhost:43171") return r.abort();
        let file =
          "dist" + (/^\/assets\/[\w.-]+$/.test(path) ? path : "/index.html");
        return r.fulfill({ path: file });
      });
      try {
        await page.goto("http://localhost:43171/customer/courts");
        const click = (name) =>
          page.getByRole("button", { name, exact: false }).click();
        await click("Mở trợ lý SmashFlow");
        await page.locator("textarea").fill("đặt sân");
        await click("Gửi tin nhắn");
        await click(single ? "Tiếp tục đặt sân" : "Tiếp tục đặt gói");
        await page.waitForURL(single ? "**/courts/2" : "**/recurring-bookings");
        await page.reload();
        if (single) await click("Xác nhận khung giờ");
        const confirm = single ? "Xác nhận đặt sân" : "Xác nhận đặt lịch";
        await click(confirm);
        await page.getByRole("dialog").waitFor();
        await page.keyboard.press("Escape");
        await click(confirm);
        await page
          .locator("#modal-emailOrPhoneNumber")
          .fill("demo@example.com");
        await page.locator("#modal-password").fill("Test1234!");
        await page
          .getByRole("dialog")
          .getByRole("button", { name: "Đăng nhập", exact: true })
          .click();
        await page.getByRole("dialog").waitFor({ state: "hidden" });
        await page.waitForLoadState("networkidle");
        assert.ok(logged && checks > 0);
        assert.equal(writes, 0);
        if (conflict) {
          assert.equal(
            await page
              .getByRole("button", { name: confirm, exact: true })
              .count(),
            0,
          );
          console.log(scenario, "PASS");
          await page.close();
          continue;
        }
        await click(confirm);
        await page.waitForLoadState("networkidle");
        assert.equal(writes, 1);
        assert.equal(
          created.path,
          single ? "/api/v1/bookings" : "/api/recurring-bookings",
        );
        assert.equal(created.body.courtId, 2);
        assert.equal(created.body.startTime.slice(0, 5), "17:00");
        assert.equal(created.body.endTime.slice(0, 5), "18:00");
        if (single) assert.equal(created.body.bookingDate, draft.bookingDate);
        else {
          assert.deepEqual(created.body.daysOfWeek, draft.daysOfWeek);
          assert.equal(created.body.startDate, draft.startDate);
          assert.equal(created.body.endDate, draft.endDate);
        }
        console.log(type, "PASS");
      } catch (e) {
        console.log((await page.locator("body").innerText()).slice(-450));
        throw e;
      }
      await page.close();
    }
  } finally {
    await browser.close();
  }
})();
