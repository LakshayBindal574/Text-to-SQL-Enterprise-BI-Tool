import json
import urllib.error
import urllib.request

from django.conf import settings

SYSTEM_PROMPT = """You translate business questions into SQL for the supplied database schema.
Return exactly one executable SQL SELECT statement and no markdown or explanation.
Never use INSERT, UPDATE, DELETE, MERGE, DROP, ALTER, CREATE, TRUNCATE, CALL,
SELECT INTO, locking clauses, or multiple statements.
Use only the exact tables and columns in the supplied schema. Join tables only
using declared foreign-key relationships. Do not invent fields.
Avoid SQL reserved words as column aliases. The database dialect is SQLite."""

MONTH_NAMES = (
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)
MONTH_CASE = "CASE strftime('%m', order_date) " + " ".join(
    f"WHEN '{month:02d}' THEN '{name}'" for month, name in enumerate(MONTH_NAMES, start=1)
) + " END"


class GroqUnavailable(RuntimeError):
    pass


class GroqService:
    def generate_sql(self, question, schema_context):
        if not settings.GROQ_API_KEY or self.is_known_demo_question(question):
            return self.generate_demo_sql(question)

        payload = {
            "model": settings.GROQ_MODEL,
            "temperature": 0,
            "max_tokens": 700,
            "messages": [
                {"role": "system", "content": SYSTEM_PROMPT},
                {
                    "role": "user",
                    "content": f"Database schema:\n{schema_context}\nBusiness question:\n{question}",
                },
            ],
        }
        request = urllib.request.Request(
            settings.GROQ_API_URL,
            data=json.dumps(payload).encode(),
            headers={
                "Authorization": f"Bearer {settings.GROQ_API_KEY}",
                "Content-Type": "application/json",
            },
            method="POST",
        )
        try:
            with urllib.request.urlopen(request, timeout=settings.GROQ_TIMEOUT) as response:
                body = json.loads(response.read())
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as exc:
            raise GroqUnavailable(f"Groq request failed: {exc}") from exc

        try:
            content = body["choices"][0]["message"]["content"]
        except (KeyError, IndexError, TypeError) as exc:
            raise GroqUnavailable("Groq returned an empty SQL response.") from exc
        if not isinstance(content, str) or not content.strip():
            raise GroqUnavailable("Groq returned an empty SQL response.")
        return self.strip_markdown(content)

    @staticmethod
    def strip_markdown(response):
        sql = response.strip()
        if sql.startswith("```"):
            sql = sql.removeprefix("```sql").removeprefix("```").strip()
            if sql.endswith("```"):
                sql = sql[:-3].strip()
        return sql

    @staticmethod
    def model_name():
        return settings.GROQ_MODEL if settings.GROQ_API_KEY else "demo-data"

    @staticmethod
    def is_known_demo_question(question):
        normalized = question.lower()
        return any(
            phrase in normalized
            for phrase in (
                "how many", "count", "month", "region", "spent", "top customer",
                "total sales", "total revenue", "list customers", "show customers",
                "list orders", "show orders",
            )
        )

    @staticmethod
    def generate_demo_sql(question):
        normalized = question.lower()
        if "month" in normalized and any(word in normalized for word in ("sale", "revenue", "amount")):
            return f"""
                SELECT {MONTH_CASE} AS month_name, SUM(net_amt) AS total_sales
                FROM orders
                WHERE strftime('%Y', order_date) = '2026'
                GROUP BY strftime('%m', order_date)
                ORDER BY MIN(order_date)
            """
        if "region" in normalized and "order" in normalized:
            return """
                SELECT c.region, COUNT(o.order_id) AS order_count
                FROM customers c JOIN orders o ON o.cust_id = c.cust_id
                GROUP BY c.region ORDER BY order_count DESC
            """
        if "spent" in normalized or "top customer" in normalized or (
            "customer" in normalized and "500" in normalized
        ):
            return """
                SELECT c.company_name, SUM(o.net_amt) AS total_spent
                FROM customers c JOIN orders o ON o.cust_id = c.cust_id
                WHERE o.status <> 'CANCELLED'
                GROUP BY c.company_name
                HAVING SUM(o.net_amt) > 500
                ORDER BY total_spent DESC
            """
        if "total" in normalized and any(word in normalized for word in ("sale", "revenue", "amount")):
            return "SELECT SUM(net_amt) AS total_sales FROM orders WHERE status <> 'CANCELLED'"
        if "how many" in normalized or "count" in normalized:
            return (
                "SELECT COUNT(*) AS customer_count FROM customers"
                if "customer" in normalized
                else "SELECT COUNT(*) AS order_count FROM orders"
            )
        if "customer" in normalized:
            return "SELECT cust_id, company_name, region, created_at FROM customers ORDER BY cust_id"
        if "order" in normalized:
            return "SELECT order_id, cust_id, order_date, net_amt, status FROM orders ORDER BY order_date DESC"
        return "SELECT COUNT(*) AS order_count FROM orders"
