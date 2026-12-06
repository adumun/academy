#!/usr/bin/env python3
"""Verify published JSON and local tool procedures in temporary directories."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
from html.parser import HTMLParser

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "examples/java/handbook"
MANIFEST = json.loads((BASE / "tool-snippets.json").read_text(encoding="utf-8"))
EXPECTED = {
    "handbook/foundations/json.md": {"json-sensor": "json", "json-measurements": "json"},
    "handbook/tools/git.md": {"git-workflow": "bash", "git-feature": "bash"},
    "handbook/tools/git-branching.md": {"git-branch-inspection": "bash"},
    "handbook/tools/markdown.md": {"markdown-project": "markdown", "markdown-execution": "markdown"},
    "handbook/tools/terminal.md": {"terminal-versions": "bash", "terminal-bash": "bash", "terminal-powershell": "powershell"},
}
EXT = {"json":"json","bash":"sh","markdown":"md","powershell":"ps1"}


def require(condition, label):
    if not condition:
        raise AssertionError(label)


def load():
    require(len(MANIFEST) == len(EXPECTED) and {x["page"] for x in MANIFEST} == set(EXPECTED),
            "Tool page inventory mismatch")
    sources = {}
    for entry in MANIFEST:
        page = entry["page"]
        md = (ROOT / "src/content/docs" / page).read_text(encoding="utf-8")
        expected = EXPECTED[page]
        require(len(entry["snippets"]) == len(expected), "Snippet count: " + page)
        ids = set()
        for item in entry["snippets"]:
            key, lang, filename = item["id"], item["language"], item["file"]
            require(key not in sources and expected.get(key) == lang and
                    filename == f"tools/{key}.{EXT[lang]}", "Invalid tool snippet")
            ticks = chr(96) * (4 if lang == "markdown" else 3)
            pattern = (rf"<!-- tool-example:{re.escape(key)} -->\n"
                       + re.escape(ticks + lang) + r"\n([\s\S]*?)\n"
                       + re.escape(ticks) + r"(?=\n|$)")
            matches = re.findall(pattern, md)
            source = (BASE / filename).read_text(encoding="utf-8").rstrip("\n")
            require(len(matches) == 1 and matches[0] == source, "Snippet drift: " + key)
            sources[key] = source
            ids.add(key)
        markers = re.findall(r"<!-- tool-example:([a-z0-9-]+) -->", md)
        require(len(markers) == len(ids) and set(markers) == ids == set(expected),
                "Unregistered marker: " + page)
    print(f"Canonical JSON/tool snippets: {len(sources)} PASS", flush=True)
    return sources


def unique_pairs(pairs):
    value = {}
    for key, item in pairs:
        if key in value:
            raise ValueError("Duplicate key rejected by local policy")
        value[key] = item
    return value


def reject_constant(value):
    raise ValueError("Nonstandard constant")


def parse(text):
    return json.loads(text, parse_constant=reject_constant, object_pairs_hook=unique_pairs)


def json_cases(sources):
    a = parse(sources["json-sensor"])
    require(a == {"sensor":"A","valor":21.5,"activo":True,"unidad":None,
                  "mediciones":[20,21,22],"origen":{"zona":"norte"}}, "Sensor values")
    require(type(a["valor"]) is float and type(a["activo"]) is bool and
            all(type(x) is int for x in a["mediciones"]), "Sensor types")
    b = parse(sources["json-measurements"])
    require(b == {"mediciones":[{"sensor":"A","valor":21},{"sensor":"B","valor":None}]},
            "Nested values and order")
    require(type(b["mediciones"][0]["valor"]) is int, "Nested integer")
    md = (ROOT / "src/content/docs/handbook/foundations/json.md").read_text(encoding="utf-8")
    examples = ["[]", '{"valor":-1}', '{"valor":1,}']
    require(all(chr(96) + e + chr(96) in md for e in examples), "Published inline examples")
    require(parse(examples[0]) == [] and parse(examples[1]) == {"valor":-1},
            "Syntax does not enforce domain")
    for value in [examples[2], '{"valor":NaN}', '{"valor":Infinity}', '{"valor":1,"valor":2}']:
        try:
            parse(value)
        except ValueError:
            pass
        else:
            raise AssertionError("Invalid syntax or duplicate-policy case accepted")
    require("valor" not in parse("{}") and parse('{"valor":null}')["valor"] is None
            and type(parse('{"valor":"21"}')["valor"]) is str, "Missing/null/text")
    print("JSON syntax, types and structure: PASS", flush=True)


def run(args, cwd, env=None):
    r = subprocess.run(args, cwd=cwd, env=env, text=True, encoding="utf-8",
                       capture_output=True, timeout=30, check=False)
    require(r.returncode == 0, f"Command failed ({args[0]}), exit {r.returncode}: {r.stderr[-500:]}")
    return r.stdout, r.stderr


def git_cases(sources, root):
    repo = root / "repository"
    repo.mkdir()
    env = {k:v for k,v in os.environ.items() if not k.startswith("GIT_")}
    env.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
               GIT_TERMINAL_PROMPT="0", LC_ALL="C.UTF-8", LANGUAGE="C")
    def git(*args):
        return run(["git", *args], repo, env)[0].strip()
    def bash(code):
        return run(["bash", "--noprofile", "--norc", "-e", "-c", code], repo, env)[0]
    git("init", "-b", "main")
    git("config", "user.name", "Academy CI")
    git("config", "user.email", "academy@example.invalid")
    git("config", "commit.gpgsign", "false")
    git("config", "core.autocrlf", "false")
    readme = repo / "README.md"
    readme.write_text("Inicial\n", encoding="utf-8")
    git("add", "README.md")
    git("commit", "-m", "base")
    readme.write_text("Inicial\nDocumentado\n", encoding="utf-8")
    (repo / "no-versionar.txt").write_text("fixture\n", encoding="utf-8")
    output = bash(sources["git-workflow"])
    require(output.count("+Documentado") == 2, "Working/staged diffs")
    require(git("log", "-1", "--format=%s") == "docs: explicar el proyecto", "Published commit")
    require(git("show", "HEAD:README.md") == "Inicial\nDocumentado", "Committed README")
    require(git("status", "--porcelain") == "?? no-versionar.txt", "Only intended file staged")
    require(git("remote") == "", "No remote")
    base = git("rev-parse", "HEAD")
    branch_output = bash(sources["git-feature"])
    require(git("branch", "--show-current") == "feature/documentacion" and
            "feature/documentacion" in branch_output, "Published branch command")
    require(git("rev-parse", "HEAD") == base, "Branch starts at base")
    readme.write_text("Inicial\nDocumentado\nFeature\n", encoding="utf-8")
    git("add", "README.md")
    git("commit", "-m", "feature")
    feature = git("rev-parse", "HEAD")
    git("switch", "main")
    (repo / "main.txt").write_text("Main\n", encoding="utf-8")
    git("add", "main.txt")
    git("commit", "-m", "main change")
    main = git("rev-parse", "HEAD")
    require(git("merge-base", main, feature) == base, "Divergent histories")
    graph = bash(sources["git-branch-inspection"])
    require("feature" in graph and "main change" in graph and
            "* main" in graph and "On branch main" in graph, "Published inspection")
    git("merge", "--no-ff", "feature/documentacion", "-m", "integrate feature")
    require(git("rev-list", "--parents", "-n", "1", "HEAD").split()[1:] == [main,feature],
            "Two merge parents")
    require(git("show", "HEAD:README.md").endswith("Feature") and
            git("show", "HEAD:main.txt") == "Main", "Integrated contents")
    require(git("status", "--porcelain") == "?? no-versionar.txt" and git("remote") == "",
            "Safe local exercise")
    print("Git staging and commit: PASS", flush=True)
    print("Git branching, divergence and merge: PASS", flush=True)


class Html(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.tags = []
        self.data = []
    def handle_starttag(self, tag, attrs):
        self.tags.append((tag, dict(attrs)))
    def handle_data(self, text):
        self.data.append(text)
    def count(self, tag):
        return sum(t == tag for t,_ in self.tags)


def markdown_cases(sources):
    import mistune
    render = mistune.create_markdown(escape=True, plugins=["task_lists"])
    a, b = Html(), Html()
    a.feed(render(sources["markdown-project"]))
    b.feed(render(sources["markdown-execution"]))
    require(a.count("h1") == 1 and a.count("h2") == 1 and a.count("li") == 2,
            "Project headings and list")
    require(("a", {"href":"https://docs.oracle.com/"}) in a.tags, "Published link")
    require(("code", {"class":"language-java"}) in a.tags and
            'System.out.println("Hola");' in "".join(a.data), "Literal Java fence")
    require(b.count("h2") == 2 and b.count("ol") == 1 and b.count("li") == 5,
            "Execution steps and checklist")
    checks = [attrs for tag,attrs in b.tags if tag == "input"]
    require(len(checks) == 2 and all(x.get("type") == "checkbox" and
            "checked" not in x and "disabled" in x for x in checks), "Unchecked tasks")
    require(("code", {"class":"language-text"}) in b.tags and
            "Salida esperada: 5" in "".join(b.data), "Expected output is literal")
    print("Markdown rendering: PASS (Mistune " + mistune.__version__ + ")", flush=True)


def terminal_cases(sources, root):
    bash_dir, pwsh_dir = root / "bash", root / "pwsh"
    bash_dir.mkdir()
    pwsh_dir.mkdir()
    def bash(code):
        return run(["bash","--noprofile","--norc","-e","-c",code], bash_dir)
    out, err = bash(sources["terminal-versions"])
    require(re.search(r'\b(?:openjdk|java) version "\d+', out+err) and
            re.search(r"\bjavac \d+",out+err) and "git version " in out+err, "Tool versions")
    out, _ = bash(sources["terminal-bash"] + "\nprintf 'ACADEMY-PWD=%s\\n' \"$PWD\"\n")
    child = bash_dir / "carpeta de prueba"
    require(child.is_dir() and not list(child.iterdir()) and
            out.splitlines() == [str(bash_dir), "ACADEMY-PWD="+str(child)], "Bash quoted path")
    print("Terminal Bash: PASS", flush=True)
    script = pwsh_dir / "exercise.ps1"
    script.write_text("$ErrorActionPreference = 'Stop'\n" + sources["terminal-powershell"] +
                      '\nWrite-Output ("ACADEMY-PWD=" + (Get-Location).Path)\n', encoding="utf-8")
    out, _ = run(["pwsh","-NoLogo","-NoProfile","-NonInteractive","-File",str(script)], pwsh_dir)
    child = pwsh_dir / "carpeta de prueba"
    require(child.is_dir() and not list(child.iterdir()) and
            "ACADEMY-PWD="+str(child) in out.splitlines(), "PowerShell quoted path")
    print("Terminal PowerShell (Linux): PASS", flush=True)


def main():
    sources = load()
    if "--sync-only" in sys.argv:
        return
    json_cases(sources)
    with tempfile.TemporaryDirectory(prefix="academy-tools-") as work:
        git_cases(sources, Path(work))
        markdown_cases(sources)
        terminal_cases(sources, Path(work))
    print("Handbook JSON/tools: 5/5 pages; 10/10 published blocks PASS", flush=True)


if __name__ == "__main__":
    main()
