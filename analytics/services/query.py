import time

from django.conf import settings
from django.db import DatabaseError, connection

from .groq import GroqService
from .schema import schema_prompt_context
from .sql_safety import require_safe_read_query


class QueryUnavailable(RuntimeError):
    pass


class QueryService:
    def __init__(self, groq_service=None):
        self.groq_service = groq_service or GroqService()

    def answer(self, question):
        generated = self.groq_service.generate_sql(question, schema_prompt_context())
        return self.execute(question, require_safe_read_query(generated))

    def execute(self, question, sql):
        deadline = time.monotonic() + settings.QUERY_TIMEOUT_SECONDS
        with connection.cursor() as cursor:
            raw_connection = connection.connection
            raw_connection.set_progress_handler(lambda: int(time.monotonic() >= deadline), 1000)
            cursor.execute("PRAGMA query_only = ON")
            try:
                cursor.execute(sql)
                columns = [description[0] for description in cursor.description]
                records = cursor.fetchmany(settings.MAX_QUERY_ROWS + 1)
            except DatabaseError as exc:
                raise QueryUnavailable(
                    f"The generated read query could not be executed: {exc}"
                ) from exc
            finally:
                raw_connection.set_progress_handler(None, 0)
                cursor.execute("PRAGMA query_only = OFF")

        truncated = len(records) > settings.MAX_QUERY_ROWS
        rows = [
            dict(zip(columns, record))
            for record in records[: settings.MAX_QUERY_ROWS]
        ]
        return {
            "question": question,
            "sql": sql,
            "columns": columns,
            "rows": rows,
            "rowCount": len(rows),
            "truncated": truncated,
            "model": self.groq_service.model_name(),
        }
