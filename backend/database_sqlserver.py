"""SQL Server storage with parameterized statements and transaction ownership."""

import os
import re
from pathlib import Path
import pyodbc

pyodbc.pooling = False

DATABASE = os.environ.get("HNUE_DATABASE", "HNUE_Learning")
INSTANCE = os.environ.get("HNUE_SQLSERVER", r".\SQLEXPRESS")
IntegrityError = pyodbc.IntegrityError


def connect_raw(database=None, autocommit=False):
    name = database or DATABASE
    if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]{0,100}", name):
        raise ValueError("Invalid database identifier")
    return pyodbc.connect(
        "DRIVER={ODBC Driver 18 for SQL Server};SERVER="
        + INSTANCE
        + ";DATABASE="
        + name
        + ";Trusted_Connection=yes;Encrypt=yes;TrustServerCertificate=yes;",
        autocommit=autocommit,
        timeout=8,
    )


def create_database():
    conn = connect_raw("master", autocommit=True)
    try:
        if not conn.execute("SELECT 1 FROM sys.databases WHERE name=?", DATABASE).fetchone():
            # DATABASE has been validated by connect_raw.
            if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]{0,100}", DATABASE):
                raise ValueError("Invalid database identifier")
            conn.execute("CREATE DATABASE [" + DATABASE + "]")
    finally:
        conn.close()


class Row(dict):
    def __getitem__(self, key):
        if isinstance(key, int):
            return list(self.values())[key]
        return super().__getitem__(key)


class Result:
    def __init__(self, cursor, lastrowid=None):
        self.cursor, self.lastrowid = cursor, lastrowid

    def fetchone(self):
        row = self.cursor.fetchone()
        if row is None:
            return None
        return Row(zip((c[0] for c in self.cursor.description), row))

    def __iter__(self):
        while True:
            row = self.fetchone()
            if row is None:
                return
            yield row


class Connection:
    def __init__(self):
        self.raw = connect_raw()

    def __enter__(self):
        return self

    def __exit__(self, kind, value, trace):
        if kind is None:
            self.raw.commit()
        else:
            self.raw.rollback()

    def close(self):
        self.raw.close()

    def executescript(self, ignored):
        cursor = self.raw.cursor()
        cursor.execute(Path(__file__).with_name("schema.sql").read_text(encoding="utf-8-sig"))
        while cursor.nextset():
            pass

    def execute(self, sql, params=()):
        # Convert the small repository's insert-or-update statements to parameterized MERGE.
        if sql.startswith("INSERT INTO plan_items VALUES"):
            sql = sql.replace(
                "INSERT INTO plan_items VALUES",
                "INSERT INTO plan_items(plan_id,course_code,term) VALUES",
                1,
            )
        match = re.fullmatch(
            r"INSERT INTO (\w+)\(([^)]+)\) VALUES\(([^)]+)\) ON CONFLICT\(([^)]+)\) DO UPDATE SET (.+)",
            sql,
        )
        if match:
            table, fields, placeholders, keys, updates = match.groups()
            columns = [v.strip() for v in fields.split(",")]
            key_columns = [v.strip() for v in keys.split(",")]
            sql = (
                "MERGE "
                + table
                + " WITH (HOLDLOCK) AS target USING (SELECT "
                + ",".join("? AS " + c for c in columns)
                + ") AS source ON "
                + " AND ".join("target." + k + "=source." + k for k in key_columns)
                + " WHEN MATCHED THEN UPDATE SET "
                + ",".join(
                    "target." + part.strip().replace("excluded.", "source.")
                    for part in updates.split(",")
                )
                + " WHEN NOT MATCHED THEN INSERT ("
                + fields
                + ") VALUES ("
                + ",".join("source." + c for c in columns)
                + ");"
            )
        if sql.startswith("INSERT OR IGNORE INTO notification_reads"):
            sql = (
                "IF NOT EXISTS(SELECT 1 FROM notification_reads WITH(UPDLOCK,HOLDLOCK) "
                "WHERE user_id=? AND notification_id=?) INSERT INTO notification_reads VALUES(?,?)"
            )
            params = tuple(params) + tuple(params)
        sql = sql.replace("WHERE key=?", "WHERE [key]=?")
        if sql.endswith(" LIMIT 100"):
            sql = sql[:-10].replace("SELECT ", "SELECT TOP (100) ", 1)
        if "EXISTS(SELECT 1 FROM notification_reads" in sql and sql.startswith("SELECT"):
            sql = sql.replace("EXISTS(SELECT 1", "CASE WHEN EXISTS(SELECT 1", 1).replace(
                "AS is_read", "THEN 1 ELSE 0 END AS is_read"
            )
        identity = re.match(
            r"INSERT INTO (users|grades|plans|plan_versions|requests|notifications|conversations|audit)\b",
            sql,
        )
        cursor = self.raw.cursor()
        if identity:
            cursor.execute(
                "SET NOCOUNT ON; " + sql + "; SELECT CAST(SCOPE_IDENTITY() AS BIGINT) AS new_id;",
                params,
            )
            while cursor.description is None:
                if not cursor.nextset():
                    break
            row = cursor.fetchone()
            return Result(cursor, row[0] if row else None)
        cursor.execute(sql, params)
        return Result(cursor)


def connect():
    return Connection()
