from django.db import connection


def get_schema():
    with connection.cursor() as cursor:
        table_names = [
            table.name
            for table in connection.introspection.get_table_list(cursor)
            if table.type == "t" and not table.name.startswith(("django_", "sqlite_"))
        ]
        tables = []
        for table_name in table_names:
            description = connection.introspection.get_table_description(cursor, table_name)
            constraints = connection.introspection.get_constraints(cursor, table_name)
            primary_keys = {
                column
                for constraint in constraints.values()
                if constraint.get("primary_key")
                for column in constraint.get("columns", [])
            }
            foreign_keys = []
            for constraint in constraints.values():
                reference = constraint.get("foreign_key")
                columns = constraint.get("columns", [])
                if reference and columns:
                    foreign_keys.append(
                        {
                            "column": columns[0],
                            "referencedTable": reference[0],
                            "referencedColumn": reference[1],
                        }
                    )
            tables.append(
                {
                    "name": table_name,
                    "columns": [
                        {
                            "name": column.name,
                            "type": str(column.type_code),
                            "nullable": bool(column.null_ok),
                            "primaryKey": column.name in primary_keys,
                        }
                        for column in description
                    ],
                    "foreignKeys": foreign_keys,
                }
            )
        return tables


def schema_prompt_context(tables=None):
    if tables is None:
        tables = get_schema()
    lines = []
    for table in tables:
        lines.append(f"Table {table['name']}:")
        for column in table["columns"]:
            text = f"  {column['name']} {column['type']}"
            if column["primaryKey"]:
                text += " PRIMARY KEY"
            if not column["nullable"]:
                text += " NOT NULL"
            lines.append(text)
        for foreign_key in table["foreignKeys"]:
            lines.append(
                f"  FOREIGN KEY ({foreign_key['column']}) REFERENCES "
                f"{foreign_key['referencedTable']}({foreign_key['referencedColumn']})"
            )
    return "\n".join(lines) + ("\n" if lines else "")
