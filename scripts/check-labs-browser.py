"""Smoke-test integrated catalogue and launch URLs; does not execute external labs."""
import json
import shutil
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from urllib.parse import urlparse, parse_qs
from playwright.sync_api import sync_playwright

root = Path(__file__).resolve().parents[1]
output = root / "portal-qa"
output.mkdir(exist_ok=True)
catalog = json.loads((root / "src/data/academic-labs/catalog.json").read_text())
published = [a for a in catalog["activities"] if a["status"] == "published"]
chrome = next((p for n in ("google-chrome","chromium","chromium-browser") if (p:=shutil.which(n))),None)
assert chrome
class Quiet(SimpleHTTPRequestHandler):
    def log_message(self,*args): pass
server=ThreadingHTTPServer(("127.0.0.1",0),partial(Quiet,directory=str(root/"dist")))
Thread(target=server.serve_forever,daemon=True).start()
base=f"http://127.0.0.1:{server.server_port}"
results=[]
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=chrome,args=["--no-sandbox","--disable-dev-shm-usage"])
        for width in (320,390,768,1440):
            for theme in ("light","dark"):
                ctx=browser.new_context(viewport={"width":width,"height":900},color_scheme=theme)
                page=ctx.new_page()
                errors=[]
                page.on("pageerror",lambda e: errors.append(str(e)))
                page.goto(base+"/",wait_until="networkidle")
                page.locator('.academy-home-intents a[href="/labs/"]').first.click()
                page.wait_for_load_state("networkidle")
                assert page.url==base+"/labs/"
                page.locator("#labs-start-q").fill("eventos")
                page.locator('.academy-labs-start button').click()
                page.wait_for_load_state("networkidle")
                assert parse_qs(urlparse(page.url).query)["q"]==["eventos"]
                assert 0<page.locator(".labs-card:visible").count()<len(published)
                page.goto(base+"/labs/explore/?topic=acciones-y-hechos&course=DSY1107",wait_until="networkidle")
                expected=[a for a in published if "acciones-y-hechos" in a["topicIds"] and "DSY1107" in a["courseCodes"]]
                assert page.locator(".labs-card:visible").count()==len(expected)>0
                page.locator(".labs-card:visible h2 a").first.click()
                page.wait_for_load_state("networkidle")
                assert page.locator(".lab-launch").get_attribute("href")=="https://academic-labs.adumun.cl"+expected[0]["path"]
                assert page.locator("iframe").count()==0
                assert page.evaluate("document.documentElement.scrollWidth <= document.documentElement.clientWidth+1")
                if width in (390,1440): page.screenshot(path=str(output/f"labs-detail-{width}-{theme}.png"),full_page=True)
                page.goto(base+"/labs/explore/?q=__no_match_123__",wait_until="networkidle")
                assert page.locator("#labs-empty").is_visible()
                assert page.locator(".labs-card:visible").count()==0
                page.locator("#labs-empty a").click()
                page.wait_for_load_state("networkidle")
                assert page.locator(".labs-card:visible").count()==len(published)
                assert page.evaluate("document.documentElement.scrollWidth <= document.documentElement.clientWidth+1")
                if width in (390,1440): page.screenshot(path=str(output/f"labs-explore-{width}-{theme}.png"),full_page=True)
                assert not errors, errors
                results.append({"width":width,"theme":theme,"status":"PASS"})
                ctx.close()
        browser.close()
finally:
    server.shutdown()
(output/"labs-qa.json").write_text(json.dumps(results,indent=2)+"\n")
print("PASS: 8/8 catalogue journeys, search, shared filters, detail, isolated launch target, empty/reset, responsive and JS checks. External runtime not executed.")
