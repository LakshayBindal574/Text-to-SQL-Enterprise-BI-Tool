# Text-to-SQL Enterprise BI Tool

A Spring Boot web application that uses Groq to translate plain-English analytics questions into SQL. It introspects the database schema, asks Groq for a query, validates that the output is a single read-only `SELECT`, and executes it with a row cap.

> **Data handling:** Groq receives the user's question and the database schema for query generation. Query result rows are not sent to Groq. Do not connect this demo to sensitive or production data without reviewing your organization's data policies.

## Requirements

- Java 17 or newer
- Maven 3.9+
- A Groq API key

## Run locally

Create a `.env` file in the project root (next to `pom.xml`) with your own Groq API key:

```sh
GROQ_API_KEY=your-groq-api-key
```

`.env` is ignored by Git and loaded automatically when Spring Boot starts. Do not commit or share it. Then start the app:

macOS / Linux:

```sh
mvn spring-boot:run
```

Windows PowerShell:

```powershell
mvn spring-boot:run
```

Alternatively, set the `GROQ_API_KEY` environment variable before launching. Restart the application after changing the key. Open [http://localhost:8080](http://localhost:8080). The default model is `openai/gpt-oss-20b`; availability and rate limits depend on your Groq account. Override it with `GROQ_MODEL`.

The app starts with an in-memory H2 database containing sample `customers` and `orders` tables. Sample data is reloaded whenever the application restarts.

The SQL prompt prefers safe aliases such as `month_num`; H2 is also configured to accept `MONTH` as an alias for compatibility with generated queries.

## Demo sign-in

The browser UI opens with a demo sign-in screen. Use `demo@querycraft.local` and `demo1234`, or the prefilled values, to enter the workspace. This is only a front-end demonstration: credentials are in the browser code, session state is stored in the tab, and the API endpoints are not protected. Do not treat it as authentication or use it to protect sensitive data.

## Workspace pages

After signing in, use the sidebar to switch between **Ask your data**, **Data schema**, and **System health**. The schema page shows searchable tables, column types, keys, and foreign-key relationships. The health page checks application/database availability and shows whether a Groq API key is configured; it does not test Groq quota or reveal the key.

Open the friendly pages directly at `/schema` and `/health`. The `/api/schema` and `/api/health` routes remain JSON endpoints for API clients.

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

The query endpoint returns the generated SQL, result columns and rows, row count, truncation status, and model name. Results are limited to 200 rows and SQL statements have a 15-second execution timeout.

## Safety notes

- Only one parsed `SELECT` statement can be executed. Data-changing statements, `SELECT INTO`, and locking clauses are rejected.
- A query is run through a read-only JDBC connection and is capped at 200 returned rows.
- SQL parsing and read-only checks are guardrails, not a substitute for database permissions. For production, connect using a database account with `SELECT` privileges only, and restrict network access to the application.
- The project uses Groq's hosted API and therefore is not an offline/local-inference implementation like the Ollama design in the original synopsis.

## Tests

```sh
mvn test
```