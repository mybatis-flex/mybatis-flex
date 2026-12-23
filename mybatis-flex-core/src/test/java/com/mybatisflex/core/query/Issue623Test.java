package com.mybatisflex.core.query;

import com.mybatisflex.core.dialect.DialectFactory;
import org.junit.Test;

import static org.junit.Assert.*;

public class Issue623Test {
    @Test
    public void functionOperand() {
        QueryColumn prefix = QueryMethods.concat(new QueryColumn("code"), QueryMethods.string("-"));
        QueryWrapper wrapper = QueryWrapper.create().from("items").where(new QueryColumn("name").likeLeft(prefix));
        String sql = DialectFactory.getDialect().buildSelectSql(wrapper);
        assertTrue(sql, sql.replace(" ", "").contains("LIKECONCAT(CONCAT(`items`.`code`,'-'),'%')"));
        assertEquals(0, CPI.getValueArray(wrapper).length);
    }

    @Test
    public void literalOperand() {
        QueryWrapper wrapper = QueryWrapper.create().from("items").where(new QueryColumn("name").likeLeft("abc"));
        assertArrayEquals(new Object[]{"abc%"}, CPI.getValueArray(wrapper));
    }

    @Test
    public void negatedOperand() {
        QueryWrapper wrapper = QueryWrapper.create().from("items")
            .where(new QueryColumn("name").notLikeRight(new QueryColumn("code")));
        String sql = DialectFactory.getDialect().buildSelectSql(wrapper);
        assertTrue(sql, sql.replace(" ", "").contains("NOTLIKECONCAT('%',`items`.`code`)"));
    }

    @Test
    public void bothWildcards() {
        QueryWrapper wrapper = QueryWrapper.create().from("items")
            .where(new QueryColumn("name").like(new QueryColumn("code")));
        String sql = DialectFactory.getDialect().buildSelectSql(wrapper);
        assertTrue(sql, sql.replace(" ", "").contains("LIKECONCAT('%',`items`.`code`,'%')"));
        assertEquals(0, CPI.getValueArray(wrapper).length);
    }
}
