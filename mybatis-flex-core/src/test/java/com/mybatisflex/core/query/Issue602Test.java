package com.mybatisflex.core.query;

import com.mybatisflex.core.dialect.DialectFactory;
import org.junit.Test;

import static org.junit.Assert.*;

public class Issue602Test {
    @Test
    public void aliased() {
        QueryTable target = new QueryTable("policy").as("p");
        QueryTable fields = new QueryTable("fields").as("f");
        QueryWrapper wrapper = QueryWrapper.create().from(target)
            .innerJoin(fields).on(new QueryColumn(target, "field_id").eq(new QueryColumn(fields, "id")))
            .where(new QueryColumn(fields, "id").eq(12));
        String sql = DialectFactory.getDialect().buildDeleteSql(wrapper);
        assertTrue(sql, sql.startsWith("DELETE `p` FROM `policy` AS `p` INNER JOIN "));
        assertArrayEquals(new Object[]{12}, CPI.getValueArray(wrapper));
    }

    @Test
    public void plain() {
        QueryTable target = new QueryTable("policy");
        QueryTable fields = new QueryTable("fields").as("f");
        QueryWrapper wrapper = QueryWrapper.create().from(target)
            .innerJoin(fields).on(new QueryColumn(target, "field_id").eq(new QueryColumn(fields, "id")))
            .where(new QueryColumn(fields, "id").eq(12));
        String sql = DialectFactory.getDialect().buildDeleteSql(wrapper);
        assertTrue(sql, sql.startsWith("DELETE `policy` FROM `policy` INNER JOIN "));
        assertArrayEquals(new Object[]{12}, CPI.getValueArray(wrapper));
    }

    @Test
    public void qualified() {
        QueryTable target = new QueryTable("app", "policy");
        QueryTable fields = new QueryTable("fields").as("f");
        QueryWrapper wrapper = QueryWrapper.create().from(target)
            .innerJoin(fields).on(new QueryColumn(target, "field_id").eq(new QueryColumn(fields, "id")))
            .where(new QueryColumn(fields, "id").eq(12));
        String sql = DialectFactory.getDialect().buildDeleteSql(wrapper);
        assertTrue(sql, sql.startsWith("DELETE `app`.`policy` FROM `app`.`policy` INNER JOIN "));
        assertArrayEquals(new Object[]{12}, CPI.getValueArray(wrapper));
    }
}
