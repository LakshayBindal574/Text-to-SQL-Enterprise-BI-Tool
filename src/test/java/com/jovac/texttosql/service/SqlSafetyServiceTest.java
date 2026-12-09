package com.jovac.texttosql.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SqlSafetyServiceTest {
    private final SqlSafetyService service = new SqlSafetyService();

    @Test
    void acceptsOneSelectStatement() {
        String sql = "SELECT c.company_name, SUM(o.net_amt) AS total_spending "
                + "FROM customers c JOIN orders o ON c.cust_id = o.cust_id "
                + "GROUP BY c.company_name HAVING SUM(o.net_amt) > 500";

        assertThat(service.requireSafeReadQuery(sql)).startsWith("SELECT");
    }

    @Test
    void rejectsWriteStatements() {
        assertThatThrownBy(() -> service.requireSafeReadQuery("DELETE FROM customers"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("read-only SELECT");
    }

    @Test
    void rejectsMultipleStatements() {
        assertThatThrownBy(() -> service.requireSafeReadQuery("SELECT 1; DELETE FROM customers"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsSelectInto() {
        assertThatThrownBy(() -> service.requireSafeReadQuery("SELECT company_name INTO backup FROM customers"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("disallowed");
    }
}