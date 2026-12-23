package com.mybatisflex.core.query;

import com.mybatisflex.core.dialect.DialectFactory;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.*;

public class Issue591Test {
    @Test
    public void emptyIn() {
        QueryWrapper wrapper = QueryWrapper.create().from("items").where(new QueryColumn("id").in(Collections.emptyList()));
        String sql = DialectFactory.getDialect().buildSelectSql(wrapper);
        assertTrue(sql, sql.endsWith("WHERE 1 = 0"));
        assertEquals(0, CPI.getValueArray(wrapper).length);
    }

    @Test
    public void betweenConditions() {
        QueryWrapper wrapper = QueryWrapper.create().from("items").where(new QueryColumn("a").eq(1))
            .and(new QueryColumn("id").in(new Object[0])).or(new QueryColumn("b").eq(2));
        String sql = DialectFactory.getDialect().buildSelectSql(wrapper);
        assertTrue(sql, sql.contains(" AND 1 = 0 OR "));
        assertArrayEquals(new Object[]{1, 2}, CPI.getValueArray(wrapper));
    }

    @Test
    public void nonemptyIn() {
        QueryWrapper wrapper = QueryWrapper.create().from("items").where(new QueryColumn("id").in(1, 2));
        String sql = DialectFactory.getDialect().buildSelectSql(wrapper);
        assertTrue(sql, sql.replace(" ", "").endsWith("IN(?,?)"));
        assertArrayEquals(new Object[]{1, 2}, CPI.getValueArray(wrapper));
    }
}
