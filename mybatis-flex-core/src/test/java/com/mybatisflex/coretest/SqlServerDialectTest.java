/*
 *  Copyright (c) 2022-2025, Mybatis-Flex (fuhai999@gmail.com).
 *  <p>
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *  <p>
 *  http://www.apache.org/licenses/LICENSE-2.0
 *  <p>
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package com.mybatisflex.coretest;

import com.mybatisflex.core.dialect.KeywordWrap;
import com.mybatisflex.core.dialect.LimitOffsetProcessor;
import com.mybatisflex.core.dialect.impl.Sqlserver2005DialectImpl;
import com.mybatisflex.core.dialect.impl.SqlserverDialectImpl;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.Test;

import static com.mybatisflex.coretest.table.AccountTableDef.ACCOUNT;
import static com.mybatisflex.coretest.table.ArticleTableDef.ARTICLE;
import static org.junit.Assert.assertEquals;

public class SqlServerDialectTest {

    @Test
    public void testSelectSqlForUpdate() {
        QueryWrapper query = new QueryWrapper().select().from(ACCOUNT)
            .where(ACCOUNT.ID.eq(1)).forUpdate();
        String sql = new SqlserverDialectImpl().forSelectByQuery(query);
        System.out.println(sql);
        assertEquals("SELECT * FROM [tb_account] WITH (UPDLOCK, ROWLOCK) WHERE [id] = ?", sql);
    }

    @Test
    public void testSelectSqlForUpdateNoWait() {
        QueryWrapper query = new QueryWrapper().select().from(ACCOUNT)
            .where(ACCOUNT.ID.eq(1)).forUpdateNoWait();
        String sql = new SqlserverDialectImpl().forSelectByQuery(query);
        System.out.println(sql);
        assertEquals("SELECT * FROM [tb_account] WITH (UPDLOCK, ROWLOCK, NOWAIT) WHERE [id] = ?", sql);
    }

    @Test
    public void testSelectSqlForUpdateWithAliasAndJoin() {
        QueryWrapper query = new QueryWrapper().select(ACCOUNT.ID)
            .from(ACCOUNT.as("account"))
            .innerJoin(ARTICLE).on(ARTICLE.ACCOUNT_ID.eq(ACCOUNT.ID))
            .where(ACCOUNT.ID.eq(1)).forUpdate();
        String sql = new SqlserverDialectImpl().forSelectByQuery(query);
        System.out.println(sql);
        assertEquals("SELECT [account].[id] FROM [tb_account] AS [account] WITH (UPDLOCK, ROWLOCK)"
            + " INNER JOIN [tb_article] WITH (UPDLOCK, ROWLOCK) ON [tb_article].[account_id] = [account].[id]"
            + " WHERE [account].[id] = ?", sql);
    }

    @Test
    public void testSelectSqlForUpdateDoesNotMutateQueryWrapper() {
        QueryWrapper query = new QueryWrapper().select().from(ACCOUNT)
            .where(ACCOUNT.ID.eq(1)).forUpdate();
        SqlserverDialectImpl dialect = new SqlserverDialectImpl();
        String firstSql = dialect.forSelectByQuery(query);
        String secondSql = dialect.forSelectByQuery(query);
        System.out.println(firstSql);
        assertEquals(firstSql, secondSql);
        assertEquals("SELECT * FROM [tb_account] WITH (UPDLOCK, ROWLOCK) WHERE [id] = ?", secondSql);
    }

    @Test
    public void testSelectSqlForUpdateSqlserver2005() {
        QueryWrapper query = new QueryWrapper().select().from(ACCOUNT)
            .where(ACCOUNT.ID.eq(1)).limit(0, 10).forUpdate();
        Sqlserver2005DialectImpl dialect = new Sqlserver2005DialectImpl(KeywordWrap.SQUARE_BRACKETS,
            LimitOffsetProcessor.SQLSERVER_2005);
        String sql = dialect.forSelectByQuery(query);
        System.out.println(sql);
        assertEquals("WITH temp_datas AS(SELECT *, ROW_NUMBER() OVER (ORDER BY CURRENT_TIMESTAMP) as __rn"
            + "  FROM [tb_account] WITH (UPDLOCK, ROWLOCK) WHERE [id] = ?)"
            + " SELECT * FROM temp_datas WHERE __rn BETWEEN 1 AND 10 ORDER BY __rn", sql);
    }

}
