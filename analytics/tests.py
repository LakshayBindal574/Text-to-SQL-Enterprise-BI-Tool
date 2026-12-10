import json
from unittest.mock import patch

from django.test import Client, TestCase, override_settings

from .models import Customer
from .services.groq import GroqService
from .services.query import QueryService, QueryUnavailable
from .services.schema import get_schema
from .services.sql_safety import UnsafeQueryError, require_safe_read_query


class SqlSafetyTests(TestCase):
    def test_accepts_single_select(self):
        self.assertTrue(
            require_safe_read_query(
                "SELECT region, COUNT(*) AS order_count FROM customers GROUP BY region"
            ).startswith("SELECT")
        )

    def test_rejects_writes_multiple_statements_and_select_into(self):
        for sql in (
            "DELETE FROM customers",
            "SELECT 1; DELETE FROM customers",
            "SELECT company_name INTO backup FROM customers",
        ):
            with self.subTest(sql=sql), self.assertRaises(UnsafeQueryError):
                require_safe_read_query(sql)


class QueryServiceTests(TestCase):
    def test_executes_demo_query_and_returns_expected_shape(self):
        result = QueryService().answer("How many orders are there?")
        self.assertEqual(result["rowCount"], 1)
        self.assertEqual(result["rows"][0]["order_count"], 10)
        self.assertEqual(result["model"], GroqService.model_name())

    def test_demo_monthly_sales_uses_sqlite_and_orders_months(self):
        result = QueryService().answer("Show total sales by month in 2026")
        self.assertEqual(
            [row["month_name"] for row in result["rows"]],
            ["January", "February", "March", "April", "May"],
        )
        self.assertEqual(result["rowCount"], 5)

    def test_row_limit_reports_truncation(self):
        with override_settings(MAX_QUERY_ROWS=2):
            result = QueryService().answer("List orders")
        self.assertEqual(result["rowCount"], 2)
        self.assertTrue(result["truncated"])

    def test_database_rejects_writes_even_if_called_directly(self):
        with self.assertRaises(QueryUnavailable):
            QueryService().execute("unsafe", "UPDATE customers SET region = 'Changed'")
        self.assertEqual(Customer.objects.get(pk=1).region, "North America")
        result = QueryService().answer("How many customers are there?")
        self.assertEqual(result["rows"][0]["customer_count"], 5)

    def test_schema_includes_sample_relationship(self):
        tables = {table["name"]: table for table in get_schema()}
        self.assertEqual(len(tables["customers"]["columns"]), 4)
        self.assertTrue(
            any(
                item["column"] == "cust_id" and item["referencedTable"] == "customers"
                for item in tables["orders"]["foreignKeys"]
            )
        )


class ApiTests(TestCase):
    def test_pages_health_and_schema_routes(self):
        client = Client()
        self.assertEqual(client.get("/").status_code, 200)
        self.assertEqual(client.get("/schema").status_code, 200)
        self.assertEqual(client.get("/health").status_code, 200)
        self.assertEqual(client.get("/api/health").json()["database"], "connected")
        self.assertEqual(
            [item["name"] for item in client.get("/api/schema").json()],
            ["customers", "orders"],
        )

    def test_query_validation_and_success(self):
        client = Client()
        endpoint = "/api/query"
        self.assertEqual(
            client.post(endpoint, data="{}", content_type="application/json").json(),
            {"message": "Please enter a question."},
        )
        too_long = client.post(
            endpoint,
            data=json.dumps({"question": "x" * 1001}),
            content_type="application/json",
        )
        self.assertEqual(too_long.status_code, 400)
        response = client.post(
            endpoint,
            data=json.dumps({"question": "How many orders are there?"}),
            content_type="application/json",
        )
        self.assertEqual(response.status_code, 200, response.content)
        self.assertEqual(response.json()["rowCount"], 1)

    def test_api_query_requires_csrf_token(self):
        client = Client(enforce_csrf_checks=True)
        client.get("/")
        csrf = client.cookies["csrftoken"].value
        response = client.post(
            "/api/query",
            data=json.dumps({"question": "How many orders are there?"}),
            content_type="application/json",
            HTTP_X_CSRFTOKEN=csrf,
        )
        self.assertEqual(response.status_code, 200, response.content)


class GroqServiceTests(TestCase):
    @override_settings(
        GROQ_API_KEY="test-key",
        GROQ_MODEL="llama-test",
        GROQ_API_URL="https://example.test/chat/completions",
    )
    @patch("analytics.services.groq.urllib.request.urlopen")
    def test_calls_groq_and_extracts_sql(self, urlopen):
        response = urlopen.return_value.__enter__.return_value
        response.read.return_value = json.dumps(
            {"choices": [{"message": {"content": "```sql\nSELECT COUNT(*) FROM orders;\n```"}}]}
        ).encode()
        sql = GroqService().generate_sql("Retrieve every order record", "Table orders")
        self.assertEqual(sql, "SELECT COUNT(*) FROM orders;")
        self.assertEqual(urlopen.call_args.args[0].get_header("Authorization"), "Bearer test-key")
        self.assertEqual(GroqService.model_name(), "llama-test")
