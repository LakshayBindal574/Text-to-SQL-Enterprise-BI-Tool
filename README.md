# Text-to-SQL Enterprise BI Tool

Querycraft is a Django web application that uses Groq to translate plain-English analytics questions into SQL. It introspects the database schema, validates that the output is a single read-only `SELECT`, and executes it with a row cap.

> **Data handling:** Groq receives the user's question and the database schema for query generation. Query result rows are not sent to Groq. Do not connect this demo to sensitive or production data without reviewing your organization's data policies.

## Requirements

- Python 3.10 or newer
- A Groq API key (optional for built-in demo questions)

## Run locally

Create and activate a virtual environment, then install dependencies:

```sh
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
```

Add your Groq API key to `.env` (see `.env.example`). `.env` is ignored by Git and loaded automatically. Never commit or share the key. Alternatively, set `GROQ_API_KEY` in your environment. The default model is `openai/gpt-oss-20b`; override it with `GROQ_MODEL`.

Initialize the database and start Django:

```sh
python manage.py migrate
python manage.py runserver 8080
```

Open [http://localhost:8080](http://localhost:8080). The default SQLite database is `analytics.sqlite3` in the project root; set `DB_NAME` to use another location.

The initial migration creates the sample `customers` and `orders` tables and loads demo data. The database persists between restarts; remove the local database file and migrate again to restore a fresh sample database.

## Demo sign-in

The browser UI opens with a demo sign-in screen. Use `demo@querycraft.local` and `demo1234`, or the prefilled values, to enter the workspace. This is only a front-end demonstration: credentials are in the browser code, session state is stored in the tab, and the API endpoints are not authenticated.

## Workspace pages

After signing in, use the sidebar to switch between **Ask your data**, **Data schema**, and **System health**. The schema page shows searchable tables, column types, keys, and foreign-key relationships. The health page checks application/database availability and shows whether a Groq API key is configured; it does not test Groq quota or reveal the key.

Open the friendly pages directly at `/schema` and `/health`. The `/api/schema` and `/api/health` routes remain JSON endpoints.

## API

- `GET /api/health` — application health
- `GET /api/schema` — discovered table, column, primary-key, and foreign-key metadata
- `POST /api/query` — generate, validate, and run a query

Example request:

```json
{
  "question": "Which customers spent more than $500 in total?"
}
```

The query endpoint returns generated SQL, result columns and rows, row count, truncation status, and model name. Results are limited to 200 rows and query execution has a 15-second timeout.

## Safety notes

- Only one parsed `SELECT` statement can execute. Data-changing statements, `SELECT INTO`, and locking clauses are rejected.
- SQLite query-only mode is enabled while executing generated SQL.
- SQL parsing and read-only checks are guardrails, not a substitute for database permissions. For production, connect using a database account with `SELECT` privileges only.
- Groq is a hosted API, so the application is not an offline/local-inference implementation.

## Tests

```sh
python manage.py test
```
