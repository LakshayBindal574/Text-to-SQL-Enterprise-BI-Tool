import re

import sqlglot
from sqlglot import exp
from sqlglot.errors import SqlglotError

DISALLOWED_EXPRESSIONS = (
    exp.Alter,
    exp.Command,
    exp.Create,
    exp.Delete,
    exp.Drop,
    exp.Insert,
    exp.Into,
    exp.Lock,
    exp.Merge,
    exp.TruncateTable,
    exp.Update,
)


class UnsafeQueryError(ValueError):
    pass


def require_safe_read_query(sql):
    if not isinstance(sql, str) or not sql.strip():
        raise UnsafeQueryError("The generated SQL query is empty.")
    try:
        statements = [statement for statement in sqlglot.parse(sql, read="sqlite") if statement is not None]
    except SqlglotError as exc:
        raise UnsafeQueryError("Generated SQL could not be parsed safely.") from exc

    if len(statements) != 1 or not isinstance(statements[0], (exp.Select, exp.Union)):
        raise UnsafeQueryError("Only a single read-only SELECT query is allowed.")
    if any(isinstance(node, DISALLOWED_EXPRESSIONS) for node in statements[0].walk()):
        raise UnsafeQueryError("The query contains a disallowed operation.")
    if re.search(r"\b(NEXTVAL|FOR\s+(UPDATE|SHARE)|LOCK\s+IN)\b", statements[0].sql(), re.I):
        raise UnsafeQueryError("The query contains a disallowed operation.")
    return statements[0].sql(dialect="sqlite")
