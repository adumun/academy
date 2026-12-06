"""Smoke test of the actual Astro dist; no production traffic or learner data."""
import json
import shutil
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread

from playwright.sync_api import sync_playwright

root = Path(__file__).resolve().parents[1]
output = root / "portal-qa"
output.mkdir(exist_ok=True)
chrome = next((p for name in ("google-chrome", "chromium", "chromium-browser")
               if (p := shutil.which(name))), None)
if not chrome:
    raise RuntimeError("Runner requires Chrome or Chromium")
class QuietHandler(SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass

server = ThreadingHTTPServer(("127.0.0.1", 0), partial(QuietHandler, directory=str(root / "dist")))
Thread(target=server.serve_forever, daemon=True).start()
base = f"http://127.0.0.1:{server.server_port}"
results = []
try:
    with sync_playwright() as p:
        browser = p.chromium.launch(executable_path=chrome, args=["--no-sandbox", "--disable-dev-shm-usage"])
        for width in (320, 390, 768, 1440):
            for theme in ("light", "dark"):
                ctx = browser.new_context(viewport={"width": width, "height": 900}, color_scheme=theme)
                page = ctx.new_page()
                errors = []
                failed = []
                page.on("pageerror", lambda e: errors.append(str(e)))
                page.on("response", lambda r: failed.append((r.status, r.url))
                        if r.status >= 400 and r.url.startswith(base)
                        and r.request.resource_type in ("document", "script", "stylesheet", "image", "font") else None)
                response = page.goto(base + "/", wait_until="networkidle")
                assert response and response.status == 200
                assert page.locator("h1").inner_text() == "Aprende construyendo. Avanza demostrando."
                for name, count in (("intents", 6), ("paths", 3), ("projects", 3)):
                    assert page.locator(f".academy-home-{name} > ul > li").count() == count
                data = page.evaluate("""() => ({
                    width: document.documentElement.clientWidth,
                    scroll: document.documentElement.scrollWidth,
                    theme: document.documentElement.dataset.theme,
                    grid: getComputedStyle(document.querySelector('.academy-home-intents ul')).display,
                    hero: getComputedStyle(document.querySelector('.hero')).backgroundColor
                })""")
                assert data["scroll"] <= data["width"] + 1, (width, theme, data)
                assert data["grid"] == "grid", data
                assert data["hero"] == "rgb(16, 46, 59)", data
                assert data["theme"] == theme, data
                if width in (390, 1440):
                    page.screenshot(path=str(output / f"home-{width}-{theme}.png"), full_page=True)
                if width == 1440 and theme == "light":
                    for selector, path in (
                        ('.hero a[href="/handbook/"]', "/handbook/"),
                        ('.academy-home-projects a[href="/projects/petcare/"]', "/projects/petcare/"),
                        ('.hero a[href="/paths/software-developer/"]', "/paths/software-developer/"),
                    ):
                        page.locator(selector).click()
                        page.wait_for_load_state("networkidle")
                        assert page.url == base + path
                        assert page.locator(".academy-home-marker").count() == 0
                        page.go_back(wait_until="networkidle")
                    page.locator("starlight-theme-select select").select_option("dark")
                    assert page.locator("html").get_attribute("data-theme") == "dark"
                assert not errors, errors
                assert not failed, failed
                results.append({"width": width, "theme": theme, "status": "PASS", "scroll": data["scroll"]})
                ctx.close()
        browser.close()
finally:
    server.shutdown()
(output / "render-qa.json").write_text(json.dumps(results, indent=2) + "\n", encoding="utf-8")
print("PASS: 8 responsive/theme combinations, semantic sections, three internal navigation journeys, theme change, no horizontal overflow or captured JS/resource errors.")
