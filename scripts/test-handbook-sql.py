#!/usr/bin/env python3
"""Execute published SQL against a private, disposable MariaDB container."""
import json
import os
from pathlib import Path
import re
import secrets
import subprocess
import time

ROOT = Path(__file__).resolve().parents[1]
EXAMPLES = ROOT / "examples/java/handbook"
MANIFEST = json.loads((EXAMPLES / "sql-snippets.json").read_text(encoding="utf-8"))
EXPECTED = {
    "sql-crud-schema", "sql-crud-read", "sql-crud-write",
    "sql-query-filter", "sql-query-inner-join", "sql-query-aggregate",
    "sql-write-insert", "sql-write-rollback", "sql-constraint-schema",
    "sql-constraint-rejections", "sql-relational-join", "sql-setup-schema-account",
    "sql-setup-inspect", "sql-setup-rollback",
}
EXPECTED_PAGES = {
    "handbook/sql/index.md", "handbook/sql/queries.md",
    "handbook/sql/constraints-and-writes.md", "handbook/sql/relational-model.md",
    "handbook/java/jdbc/setup-mariadb.md",
}
IMAGE = "mariadb:11.4"


def require(condition, label):
    if not condition:
        raise AssertionError(label)


def load_snippets():
    snippets = {}
    require(len(MANIFEST) == 5 and {e["page"] for e in MANIFEST} == EXPECTED_PAGES,
            "SQL page inventory differs")
    for entry in MANIFEST:
        md = (ROOT / "src/content/docs" / entry["page"]).read_text(encoding="utf-8")
        ids = set()
        for item in entry["snippets"]:
            key = item["id"]
            require(key in EXPECTED and key not in snippets and item["file"] == f"sql/{key}.sql",
                    "Invalid/duplicate SQL snippet")
            pattern = rf"<!-- sql-example:{re.escape(key)} -->\n```sql\n([\s\S]*?)\n```(?=\n|$)"
            matches = re.findall(pattern, md)
            source = (EXAMPLES / item["file"]).read_text(encoding="utf-8").rstrip()
            require(len(matches) == 1 and matches[0] == source, f"SQL snippet drift: {key}")
            snippets[key] = source
            ids.add(key)
        markers = re.findall(r"<!-- sql-example:([a-z0-9-]+) -->", md)
        require(len(markers) == len(ids) and set(markers) == ids and
                len(re.findall(r"^```sql$", md, re.M)) == len(ids), "Unregistered SQL block")
    require(set(snippets) == EXPECTED, "Missing SQL snippets")
    print(f"Canonical SQL snippets: {len(snippets)} PASS", flush=True)
    return snippets


def call(args, *, data=None, env=None, timeout=45):
    return subprocess.run(args, input=data, env=env, text=True, encoding="utf-8",
                          capture_output=True, timeout=timeout, check=False)


def checked(result, label):
    # Never print SQL text, credentials, or raw SHOW GRANTS output.
    codes = re.findall(r"(?m)^ERROR (\d+) \(([A-Z0-9]+)\)", result.stderr)
    diagnostic = ", ".join(f"{code}/{state}" for code, state in codes) or "no SQL code"
    supplied = re.search(r"using password: (YES|NO)", result.stderr, re.I)
    if supplied:
        diagnostic += "; password supplied=" + supplied.group(1).upper()
    require(result.returncode == 0, f"{label}: exit {result.returncode}; {diagnostic}")
    return result.stdout.strip().splitlines()


class Suite:
    def __init__(self, container, snippets, password):
        self.container = container
        self.snippets = snippets
        self.password = password
        self.executed = set()
        self.socket = None

    def client(self, sql, *, database=True, user=False, expected_error=None, wrong_password=False):
        command = ["docker", "exec", "-i"]
        if user:
            # This is a synthetic, disposable test credential, not a production
            # secret. Explicitly bypass client defaults and select the server's
            # socket and native authentication plugin. The password is read
            # inside the isolated container, never in host argv or CI output.
            require(self.socket is not None, "Server socket not established")
            config = "/tmp/academy-sql-client-invalid.cnf" if wrong_password else "/tmp/academy-sql-client.cnf"
            shell = ('set -eu; password=$(sed -n "s/^password=//p" "$1"); '
                     'test -n "$password"; shift; '
                     'unset MYSQL_PWD MARIADB_PWD; '
                     'exec mariadb --no-defaults --protocol=socket '
                     '--default-auth=mysql_native_password --user=academy_lab '
                     '--password="$password" "$@"')
            command += [self.container, "sh", "-c", shell, "mariadb", config,
                        "--socket=" + self.socket]
        else:
            command += [self.container, "sh", "-c",
                        'MYSQL_PWD="$MARIADB_ROOT_PASSWORD" exec mariadb -uroot "$@"', "mariadb"]
        command += ["--batch", "--raw", "--skip-column-names", "--default-character-set=utf8mb4"]
        if database:
            command += ["preparacion_db"]
        result = call(command, data=sql + "\n")
        if expected_error is not None:
            # A failed shell, timeout or unrelated SQL error must not pass a negative case.
            codes = re.findall(r"(?m)^ERROR (\d+) \([A-Z0-9]+\)", result.stderr)
            require(result.returncode == 1 and codes == [str(expected_error)],
                    f"Expected SQL error {expected_error}, observed codes {codes}, exit {result.returncode}")
            return []
        return checked(result, "MariaDB application statement" if user else "MariaDB admin statement")

    def run(self, key, **kwargs):
        rows = self.client(self.snippets[key], **kwargs)
        self.executed.add(key)
        return rows

    def equal(self, actual, expected, label):
        require(actual == expected, label)

    def fresh(self):
        self.client("DROP DATABASE IF EXISTS preparacion_db;", database=False)

    def books(self):
        self.fresh()
        self.run("sql-crud-schema", database=False)
        self.equal(self.client("SELECT ENGINE FROM information_schema.TABLES "
                               "WHERE TABLE_SCHEMA='preparacion_db' AND TABLE_NAME='libro';"),
                   ["InnoDB"], "Transactional engine expected")
        self.equal(self.client("SELECT id,titulo FROM libro ORDER BY id;"),
                   ["1\tJava esencial", "2\tBases de datos"], "Initial rows")

    def crud(self):
        self.books()
        self.equal(self.run("sql-crud-read"),
                   ["1\tJava esencial", "2\tBases de datos", "1\tJava esencial"], "CRUD read and order")
        self.run("sql-crud-write")
        self.equal(self.client("SELECT id,titulo FROM libro ORDER BY id;"),
                   ["1\tPOO aplicada", "3\tPOO"], "CRUD exact persisted rows")
        self.equal(self.client("DELETE FROM libro WHERE id=99; SELECT ROW_COUNT();"),
                   ["0"], "Missing delete")
        self.client("INSERT INTO libro(titulo) VALUES(NULL);", expected_error=1048)
        self.equal(self.client("SELECT COUNT(*) FROM libro;"), ["2"], "Rejected writes preserve rows")
        print("SQL and CRUD: PASS", flush=True)

    def queries(self):
        self.books()
        self.client("INSERT INTO libro(titulo) VALUES('Java esencial'),('SQL');")
        self.equal(self.run("sql-query-filter"),
                   ["1\tJava esencial", "3\tJava esencial"], "Prefix and tie-break")
        self.equal(self.run("sql-query-inner-join"), [], "INNER JOIN empty")
        self.client("INSERT INTO prestamo(libro_id,fecha) VALUES (1,'2026-01-01'),(1,'2026-01-02');")
        # Execute the exact SELECT portion of the published CREATE+SELECT block again.
        source = self.snippets["sql-query-inner-join"]
        parts = source.split("\n\n", 1)
        require(len(parts) == 2 and parts[1].startswith("SELECT "), "JOIN block structure changed")
        self.equal(self.client(parts[1]),
                   ["1\tJava esencial\t2026-01-01", "1\tJava esencial\t2026-01-02"], "INNER JOIN cardinality")
        self.equal(self.run("sql-query-aggregate"),
                   ["1\tJava esencial\t2", "2\tBases de datos\t0", "3\tJava esencial\t0", "4\tSQL\t0"],
                   "LEFT JOIN COUNT(p.id) and group ordering")
        self.equal(self.client("SELECT l.id,COUNT(*),COUNT(p.id) FROM libro l LEFT JOIN prestamo p "
                               "ON p.libro_id=l.id GROUP BY l.id ORDER BY l.id;"),
                   ["1\t2\t2", "2\t1\t0", "3\t1\t0", "4\t1\t0"], "COUNT(*) vs COUNT(column)")
        self.equal(self.client("SELECT l.id FROM libro l LEFT JOIN prestamo p ON p.libro_id=l.id "
                               "WHERE p.id IS NULL ORDER BY l.id;"), ["2","3","4"], "IS NULL")
        self.equal(self.client("SELECT l.id FROM libro l LEFT JOIN prestamo p ON p.libro_id=l.id "
                               "WHERE p.id = NULL ORDER BY l.id;"), [], "NULL equality is UNKNOWN")
        self.equal(self.client("SELECT id FROM libro WHERE titulo LIKE 'Inexistente%';"), [], "No match")
        print("SQL queries: PASS", flush=True)

    def constraints(self):
        self.books()
        self.equal(self.run("sql-write-insert"), ["3\tManual de Java"], "Insert generated ID")
        self.equal(self.run("sql-write-rollback"),
                   ["1\tJava esencial", "1", "1\tJava actualizado"], "Update count and in-transaction read")
        self.equal(self.client("SELECT id,titulo FROM libro WHERE id=1;"),
                   ["1\tJava esencial"], "Independent session after rollback")
        self.run("sql-constraint-schema")
        # This block contains four independent negative examples, as the guide instructs.
        statements = self.snippets["sql-constraint-rejections"].splitlines()
        require(len(statements) == 4 and all(s.startswith("INSERT INTO nivel_demo ") and s.endswith(";")
                                            for s in statements), "Negative block shape changed")
        for statement, code in zip(statements, [1062, 1062, 4025, 1048]):
            self.client(statement, expected_error=code)
        self.executed.add("sql-constraint-rejections")
        self.equal(self.client("SELECT id,etiqueta,valor FROM nivel_demo ORDER BY id;"),
                   ["1\tA\t30"], "Rejected constraints leave valid row unchanged")
        print("SQL constraints and writes: PASS", flush=True)

    def relational(self):
        self.fresh()
        self.client("CREATE DATABASE preparacion_db;", database=False)
        self.equal(self.run("sql-relational-join"), ["Parlante\tAudio", "Microfono\tAudio"], "Relational JOIN")
        self.client("INSERT INTO producto_demo VALUES(12,'Invalido',99);", expected_error=1452)
        self.client("DELETE FROM categoria_demo WHERE id=1;", expected_error=1451)
        self.equal(self.client("SELECT id,categoria_id FROM producto_demo ORDER BY id;"),
                   ["10\t1", "11\t1"], "Foreign key preserves existing rows")
        print("SQL relational model: PASS", flush=True)

    def configure_client(self, path, password):
        require(path in {"/tmp/academy-sql-client.cnf", "/tmp/academy-sql-client-invalid.cnf"},
                "Unexpected client config path")
        require(re.fullmatch(r"[a-zA-Z0-9-]+", password) is not None, "Unsafe option file value")
        # The file is created only inside our disposable, network-isolated container.
        # Supply its contents via stdin; neither credentials nor hashes appear in argv/logs.
        result = call(["docker", "exec", "-i", self.container, "sh", "-c",
                       'umask 077; cat > "$1"; chmod 600 "$1"; test "$(stat -c %a "$1")" = 600',
                       "sh", path], data="[client]\npassword=" + password + "\n")
        checked(result, "Private client option file")
        # Compare captured bytes without printing their contents or including them in errors.
        actual = call(["docker", "exec", self.container, "cat", path])
        require(actual.returncode == 0 and actual.stdout == "[client]\npassword=" + password + "\n",
                "Private client option file content mismatch")

    def setup(self):
        self.fresh()
        source = self.snippets["sql-setup-schema-account"]
        marker = "REEMPLAZAR_CON_CONTRASENA_LOCAL"
        require(source.count(marker) == 1, "Password placeholder changed")
        self.client(source.replace(marker, self.password), database=False)
        self.executed.add("sql-setup-schema-account")
        # Verify account creation and password material independently, without
        # emitting the password or its hash. MariaDB 11.4 defaults to native auth.
        require(re.fullmatch(r"[0-9a-f]{48}", self.password) is not None, "Invalid generated password")
        self.equal(self.client("SELECT COUNT(*) FROM mysql.user WHERE User='academy_lab' "
                               "AND Host='localhost' AND plugin='mysql_native_password' "
                               "AND authentication_string=PASSWORD('" + self.password + "');",
                               database=False), ["1"], "Created account/plugin/password mismatch")
        print("MariaDB local account and credential match: PASS", flush=True)
        sockets = self.client("SELECT @@socket;", database=False)
        require(len(sockets) == 1 and sockets[0].startswith("/") and "\\n" not in sockets[0],
                "Expected an absolute MariaDB Unix socket")
        self.socket = sockets[0]
        self.equal(self.client("SELECT COUNT(*) FROM mysql.user WHERE User='academy_lab' "
                               "AND Host='localhost' AND ssl_type='';", database=False),
                   ["1"], "Unexpected account TLS requirement")
        self.configure_client("/tmp/academy-sql-client.cnf", self.password)
        self.configure_client("/tmp/academy-sql-client-invalid.cnf", "invalid-password-for-negative-test")
        print("MariaDB private credential files and server socket: PASS", flush=True)
        # Isolate authentication from the subsequent published inspection block.
        self.equal(self.client("SELECT CURRENT_USER();", user=True, database=False),
                   ["academy_lab@localhost"], "Application account authentication")
        print("MariaDB local application authentication: PASS", flush=True)
        rows = self.run("sql-setup-inspect", user=True)
        require(len(rows) == 4 and rows[:2] == ["preparacion_db", "academy_lab@localhost"],
                "Unexpected schema, account, grants, or nonempty table")
        # SHOW GRANTS includes password hash on some versions. Do not echo it.
        usage, crud = rows[2:]
        require(usage.startswith("GRANT USAGE ON *.* TO "), "Unexpected global privileges")
        require(crud == "GRANT SELECT, INSERT, UPDATE, DELETE ON `preparacion_db`.* TO `academy_lab`@`localhost`",
                "Unexpected database grants")
        self.client("SELECT 1;", user=True, wrong_password=True, expected_error=1045)
        self.client("CREATE TABLE prohibida(id INT);", user=True, expected_error=1142)
        self.equal(self.run("sql-setup-rollback", user=True), ["1\tPrueba local"], "Local transaction row")
        self.equal(self.client("SELECT id,titulo FROM libro;", user=True), [], "Independent rollback")
        self.client("INSERT INTO libro(titulo) VALUES('Permisos');", user=True)
        self.equal(self.client("SELECT titulo FROM libro;", user=True), ["Permisos"], "Allowed insert and read")
        self.client("UPDATE libro SET titulo='Actualizado' WHERE titulo='Permisos';", user=True)
        self.equal(self.client("SELECT titulo FROM libro;", user=True), ["Actualizado"], "Allowed update")
        self.client("DELETE FROM libro WHERE titulo='Actualizado';", user=True)
        self.equal(self.client("SELECT COUNT(*) FROM libro;", user=True), ["0"], "Allowed delete")
        print("MariaDB setup and least privilege: PASS", flush=True)


def main():
    snippets = load_snippets()
    if "--sync-only" in __import__("sys").argv:
        return
    root_password, app_password = secrets.token_hex(24), secrets.token_hex(24)
    if os.getenv("GITHUB_ACTIONS"):
        print(f"::add-mask::{root_password}", flush=True)
        print(f"::add-mask::{app_password}", flush=True)
    name = "academy-sql-" + secrets.token_hex(8)
    checked(call(["docker", "pull", IMAGE], timeout=180), "Pull MariaDB")
    for line in checked(call(["docker", "image", "inspect", "--format", "{{index .RepoDigests 0}}", IMAGE]),
                        "Record image digest"):
        print(line, flush=True)
    env = dict(os.environ, MARIADB_ROOT_PASSWORD=root_password)
    checked(call(["docker", "run", "--rm", "-d", "--name", name, "--network", "none",
                  "-e", "MARIADB_ROOT_PASSWORD", IMAGE], env=env), "Start isolated MariaDB")
    try:
        for _ in range(60):
            if call(["docker", "exec", name, "healthcheck.sh", "--connect", "--innodb_initialized"]).returncode == 0:
                break
            time.sleep(2)
        else:
            raise AssertionError("MariaDB startup timeout")
        suite = Suite(name, snippets, app_password)
        print("MariaDB version: " + suite.client("SELECT VERSION();", database=False)[0], flush=True)
        suite.crud()
        suite.queries()
        suite.constraints()
        suite.relational()
        suite.setup()
        require(suite.executed == EXPECTED, "Not all published SQL snippets executed")
        print("Handbook SQL: 5/5 pages; 14/14 published blocks PASS", flush=True)
    finally:
        call(["docker", "rm", "-f", name])


if __name__ == "__main__":
    main()
