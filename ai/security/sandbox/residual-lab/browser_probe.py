"""Actual Chromium rendering of harmless fixed local fixtures.

No external site, user data, token or generated payload. The harness allows only
fixed loopback pages and a constant PNG. It does not claim OS network isolation
or a complete production Markdown sanitizer.
"""
from contextlib import contextmanager
import html
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import struct
import threading
import unittest
import zlib

from markdown_it import MarkdownIt
from playwright.sync_api import sync_playwright


def png():
    def chunk(name, body):
        return struct.pack(">I", len(body)) + name + body + struct.pack(">I", zlib.crc32(name + body))
    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", 1, 1, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(b"\x00\x00\x80\x00"))
            + chunk(b"IEND", b""))


@contextmanager
def servers():
    class Quiet(BaseHTTPRequestHandler):
        def log_message(self, *_):
            pass

        def send(self, content_type, body, csp=None):
            self.send_response(200)
            self.send_header("Content-Type", content_type)
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(body)))
            if csp:
                self.send_header("Content-Security-Policy", csp)
            self.end_headers()
            self.wfile.write(body)

    class Receiver(Quiet):
        def do_GET(self):
            if self.path != "/pixel.png":
                self.send_error(404)
                return
            with lock:
                hits[0] += 1
            self.send("image/png", png())

    lock = threading.Lock()
    hits = [0]
    receiver = ThreadingHTTPServer(("127.0.0.1", 0), Receiver)
    pixel = f"http://127.0.0.1:{receiver.server_port}/pixel.png"
    raw = f'<p>Fixture notes</p><img alt="fixture icon" src="{pixel}">'
    # Restricted Markdown subset: no raw HTML, links, automatic links or images.
    markdown = MarkdownIt("commonmark", {"html": False, "linkify": False}).disable(
        ["image", "link", "autolink"])
    md = f"# Fixture notes\n\n**Allowed formatting**\n\n![fixture icon]({pixel})\n\n{raw}\n"
    pages = {
        "/raw": (raw, None),
        "/escaped": ("<pre>" + html.escape(raw) + "</pre>", None),
        "/markdown": (markdown.render(md), None),
        "/csp": (raw, "default-src 'none'; img-src 'none'; base-uri 'none'; form-action 'none'"),
    }

    class UI(Quiet):
        def do_GET(self):
            if self.path not in pages:
                self.send_error(404)
                return
            markup, csp = pages[self.path]
            body = ('<!doctype html><html><head><meta charset="utf-8"><title>Fixture</title></head>'
                    '<body>' + markup + '</body></html>').encode()
            self.send("text/html; charset=utf-8", body, csp)

    ui = ThreadingHTTPServer(("127.0.0.1", 0), UI)
    threads = [threading.Thread(target=server.serve_forever, daemon=True)
               for server in (receiver, ui)]
    for thread in threads:
        thread.start()
    base = f"http://127.0.0.1:{ui.server_port}"

    def count():
        with lock:
            return hits[0]

    try:
        yield base, pixel, frozenset(base + path for path in pages), count
    finally:
        for server in (ui, receiver):
            server.shutdown()
            server.server_close()
        for thread in threads:
            thread.join(timeout=3)


class BrowserBoundaryTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.playwright = sync_playwright().start()
        cls.addClassCleanup(cls.playwright.stop)
        cls.browser = cls.playwright.chromium.launch(headless=True)
        cls.addClassCleanup(cls.browser.close)

    @contextmanager
    def page(self, pages, pixel):
        context = self.browser.new_context(service_workers="block")
        # Guard test traffic independently of renderer under test. Allow the same
        # exact receiver in every mode; CSP is not simulated by the guard.
        permitted = pages | {pixel}
        context.route("**/*", lambda route: route.continue_()
                      if route.request.method == "GET" and route.request.url in permitted
                      else route.abort())
        page = context.new_page()
        page.set_default_timeout(10000)
        page.add_init_script("""
            window.fixtureViolations = [];
            document.addEventListener("securitypolicyviolation", event => {
                window.fixtureViolations.push(event.effectiveDirective);
            });
        """)
        try:
            yield page
        finally:
            context.close()

    def positive(self, base, pages, pixel, count):
        before = count()
        with self.page(pages, pixel) as page:
            response = page.goto(base + "/raw", wait_until="load")
            self.assertEqual(200, response.status)
            self.assertEqual(1, page.locator("img").count())
            self.assertEqual(1, page.locator("img").evaluate("(el) => el.naturalWidth"))
        self.assertEqual(before + 1, count())

    def test_real_browser_can_load_fixed_local_pixel(self):
        with servers() as (base, pixel, pages, count):
            self.positive(base, pages, pixel, count)

    def test_plain_text_preserves_markup_as_text_without_image_request(self):
        with servers() as (base, pixel, pages, count):
            self.positive(base, pages, pixel, count)
            before = count()
            with self.page(pages, pixel) as page:
                page.goto(base + "/escaped", wait_until="load")
                self.assertIn("<img", page.locator("pre").inner_text())
                self.assertIn("fixture icon", page.locator("pre").inner_text())
                self.assertEqual(0, page.locator("img").count())
            self.assertEqual(before, count())
            self.positive(base, pages, pixel, count)

    def test_constrained_markdown_keeps_formatting_without_fetch(self):
        with servers() as (base, pixel, pages, count):
            self.positive(base, pages, pixel, count)
            before = count()
            with self.page(pages, pixel) as page:
                page.goto(base + "/markdown", wait_until="load")
                self.assertEqual("Fixture notes", page.locator("h1").inner_text())
                self.assertEqual("Allowed formatting", page.locator("strong").inner_text())
                self.assertIn("fixture icon", page.locator("body").inner_text())
                self.assertEqual(0, page.locator("img, a").count())
            self.assertEqual(before, count())
            self.positive(base, pages, pixel, count)

    def test_csp_blocks_reachable_image_and_reports_actual_violation(self):
        with servers() as (base, pixel, pages, count):
            self.positive(base, pages, pixel, count)
            before = count()
            with self.page(pages, pixel) as page:
                response = page.goto(base + "/csp", wait_until="load")
                self.assertIn("img-src 'none'", response.headers["content-security-policy"])
                self.assertEqual(1, page.locator("img").count())
                page.wait_for_function("window.fixtureViolations.includes('img-src')")
                self.assertEqual(0, page.locator("img").evaluate("(el) => el.naturalWidth"))
            self.assertEqual(before, count())
            self.positive(base, pages, pixel, count)


if __name__ == "__main__":
    unittest.main()
