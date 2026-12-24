package com.mybatisflex.coretest;

import com.mybatisflex.core.dialect.IDialect;
import com.mybatisflex.core.dialect.KeywordWrap;
import com.mybatisflex.core.dialect.LimitOffsetProcessor;
import com.mybatisflex.core.dialect.impl.SqlserverDialectImpl;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.Test;

import static com.mybatisflex.coretest.table.AccountTableDef.ACCOUNT;
import static org.junit.Assert.assertEquals;

public class SqlServerPaginationTest {

    private final IDialect dialect = new SqlserverDialectImpl(KeywordWrap.SQUARE_BRACKETS, LimitOffsetProcessor.SQLSERVER);

    @Test
    public void offsetWithoutOrderBy() {
        QueryWrapper query = QueryWrapper.create().select().from(ACCOUNT);
        assertEquals("SELECT * FROM [tb_account] ORDER BY (SELECT 1) OFFSET 0 ROWS FETCH NEXT 10 ROWS ONLY",
            dialect.forSelectByQuery(query.limit(0, 10)));
        assertEquals("SELECT * FROM [tb_account] ORDER BY (SELECT 1) OFFSET 10 ROWS FETCH NEXT 10 ROWS ONLY",
            dialect.forSelectByQuery(query.limit(10, 10)));
    }

    @Test
    public void explicitOrderByIsPreserved() {
        QueryWrapper query = QueryWrapper.create().select().from(ACCOUNT).orderBy(ACCOUNT.ID.desc()).limit(10, 5);
        assertEquals("SELECT * FROM [tb_account] ORDER BY [id] DESC OFFSET 10 ROWS FETCH NEXT 5 ROWS ONLY",
            dialect.forSelectByQuery(query));
    }

    @Test
    public void limitWithoutOffsetStillUsesTop() {
        QueryWrapper query = QueryWrapper.create().select().from(ACCOUNT).limit(10);
        assertEquals("SELECT TOP 10 * FROM [tb_account]", dialect.forSelectByQuery(query));
    }
}
