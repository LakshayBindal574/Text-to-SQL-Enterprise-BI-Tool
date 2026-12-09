package com.jovac.texttosql.service;

import java.util.List;
import java.util.regex.Pattern;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.select.Select;
import org.springframework.stereotype.Service;

@Service
public class SqlSafetyService {
    private static final Pattern DISALLOWED_OPERATIONS = Pattern.compile(
            "(?i)\\b(INSERT|UPDATE|DELETE|MERGE|DROP|ALTER|CREATE|TRUNCATE|CALL|GRANT|REVOKE|INTO|"
                    + "NEXTVAL|FOR\\s+(UPDATE|SHARE)|LOCK\\s+IN)\\b");

    public String requireSafeReadQuery(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("The generated SQL query is empty.");
        }
        try {
            Statements parsed = CCJSqlParserUtil.parseStatements(sql);
            List<Statement> statements = parsed;
            if (statements.size() != 1 || !(statements.get(0) instanceof Select)) {
                throw new IllegalArgumentException("Only a single read-only SELECT query is allowed.");
            }
            if (DISALLOWED_OPERATIONS.matcher(statements.get(0).toString()).find()) {
                throw new IllegalArgumentException("The query contains a disallowed operation.");
            }
            return statements.get(0).toString();
        } catch (JSQLParserException exception) {
            throw new IllegalArgumentException("Generated SQL could not be parsed safely.", exception);
        }
    }
}