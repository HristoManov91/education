"""Actual Chromium panel against the owned child; no provider or external page."""
import unittest
from playwright.sync_api import expect, sync_playwright
from sidecar import Manager
from test_sidecar import event


class BrowserTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.pw = sync_playwright().start()
        cls.addClassCleanup(cls.pw.stop)
        cls.browser = cls.pw.chromium.launch(headless=True)
        cls.addClassCleanup(cls.browser.close)

    def panel(self, manager, *, wrong_grant=False):
        context = self.browser.new_context(service_workers="block")
        self.addCleanup(context.close)
        panel = manager.origin + "/panel/alpha"
        api = manager.origin + "/sessions/alpha/ui/messages"
        foreign = manager.origin + "/sessions/beta/ui/messages"
        token = manager.tokens["alpha"]["ui"]

        def route(r):
            url, method = r.request.url, r.request.method
            if url in (panel, manager.origin + "/panel.js") and method == "GET":
                r.continue_()
            elif url == api and method in ("GET", "POST"):
                r.continue_(headers={**r.request.headers, "authorization": "Bearer " + token})
            elif url == foreign and method == "GET" and wrong_grant:
                # Deliberately attach the wrong session's grant to prove server refusal.
                r.continue_(headers={**r.request.headers, "authorization": "Bearer " + token})
            else:
                r.abort()

        context.route("**/*", route)
        page = context.new_page()
        page.set_default_timeout(10000)
        response = page.goto(panel, wait_until="load")
        self.assertEqual(200, response.status)
        csp = response.headers["content-security-policy"]
        self.assertIn("script-src 'self'", csp)
        self.assertIn("connect-src 'self'", csp)
        self.assertNotIn("unsafe-eval", csp)
        self.assertNotIn("unsafe-inline", csp)
        return page

    def test_actual_panel_sends_note_and_receives_agent_diagnostics_as_text(self):
        with Manager() as manager:
            page = self.panel(manager)
            page.locator("#note").fill("review fixture")
            page.locator("#send").click()
            expect(page.locator("#status")).to_have_text("sent", timeout=10000)
            self.assertEqual("review fixture", manager.messages("alpha", "agent")[1]["messages"][0]["text"])
            text = "<b>fixed diagnostic</b>"
            self.assertEqual(201, manager.messages("alpha", "agent", event(kind="diagnostic", text=text))[0])
            page.locator("#refresh").click()
            expect(page.locator("#status")).to_have_text("refreshed", timeout=10000)
            self.assertEqual(text, page.locator("#inbox").inner_text())
            self.assertEqual(0, page.locator("#inbox b").count())
            self.assertNotIn(manager.tokens["alpha"]["ui"], page.content())
            self.assertNotIn(manager.tokens["alpha"]["ui"], page.url)

    def test_browser_foreign_session_denied_even_with_valid_other_grant(self):
        with Manager() as manager:
            self.assertEqual(201, manager.messages("beta", "agent",
                                                   event(kind="diagnostic", text="beta-only"))[0])
            page = self.panel(manager, wrong_grant=True)
            result = page.evaluate("""async () => {
                const r = await fetch('/sessions/beta/ui/messages');
                return {status: r.status, body: await r.json()};
            }""")
            self.assertEqual({"status": 403, "body": {"error": "grant_denied"}}, result)
            page.locator("#refresh").click()
            expect(page.locator("#status")).to_have_text("refreshed", timeout=10000)
            self.assertEqual("", page.locator("#inbox").inner_text())


if __name__ == "__main__":
    unittest.main()
