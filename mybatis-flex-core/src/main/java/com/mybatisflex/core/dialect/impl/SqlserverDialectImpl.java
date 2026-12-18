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
package com.mybatisflex.core.dialect.impl;

import com.mybatisflex.core.dialect.KeywordWrap;
import com.mybatisflex.core.dialect.LimitOffsetProcessor;
import com.mybatisflex.core.dialect.OperateType;
import com.mybatisflex.core.query.CPI;
import com.mybatisflex.core.query.QueryTable;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.query.SelectQueryTable;
import com.mybatisflex.core.util.CollectionUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static com.mybatisflex.core.constant.SqlConsts.ASTERISK;

public class SqlserverDialectImpl extends CommonsDialectImpl {

    private static final String FOR_UPDATE = "FOR UPDATE";
    private static final String FOR_UPDATE_NOWAIT = "FOR UPDATE NOWAIT";
    private static final String LOCK_HINT = " WITH (UPDLOCK, ROWLOCK)";
    private static final String LOCK_HINT_NOWAIT = " WITH (UPDLOCK, ROWLOCK, NOWAIT)";

    public static final Set<String> keywords = CollectionUtil.newHashSet("ADD", "ALL", "ALTER", "AND", "ANY", "AS",
        "ASC", "BACKUP", "BEGIN", "BETWEEN", "BREAK", "BROWSE", "BULK", "BY", "CASCADE", "CASE", "CHECK", "CHECKPOINT",
        "CLOSE", "CLUSTERED", "COALESCE", "COLUMN", "COMMIT", "COMMITTED", "COMPUTE", "CONFIRM", "CONNECT",
        "CONSTRAINT", "CONTAINS", "CONTAINSTABLE", "CONTINUE", "CONVERT", "CREATE", "CROSS", "CURRENT", "CURRENT_DATE",
        "CURRENT_TIME", "CURRENT_TIMESTAMP", "CURRENT_USER", "CURSOR", "DATABASE", "DBCC", "DEALLOCATE", "DECLARE",
        "DEFAULT", "DELETE", "DENY", "DESC", "DISTINCT", "DISTRIBUTED", "DOUBLE", "DROP", "DUMP", "ELSE", "END",
        "ERRLVL", "ESCAPE", "EXCEPT", "EXEC", "EXECUTE", "EXISTS", "EXIT", "EXTERNAL", "FETCH", "FILE", "FILLFACTOR",
        "FOR", "FOREIGN", "FREETEXT", "FREETEXTTABLE", "FROM", "FULL", "FUNCTION", "GOTO", "GRANT", "GROUP", "HAVING",
        "HOLDLOCK", "IDENTITY", "IDENTITY_INSERT", "IDENTITYCOL", "IF", "IN", "INDEX", "INNER", "INSERT", "INTERSECT",
        "INTO", "IS", "JOIN", "KEY", "KILL", "LEFT", "LIKE", "LINENO", "LOAD", "MAX", "MIN", "NATIONAL", "NOCHECK",
        "NONCLUSTERED", "NOT", "NULL", "NULLIF", "OF", "OFF", "OFFSETS", "ON", "OPEN", "OPENDATASOURCE", "OPENQUERY",
        "OPENROWSET", "OPTION", "OR", "ORDER", "OUTER", "OVER", "PERCENT", "PIPE", "PLAN", "PRECISION", "PREPARE",
        "PRIMARY", "PRINT", "PRIVILEGES", "PROC", "PROCEDURE", "PUBLIC", "RAISERROR", "READ", "READTEXT", "RECONFIGURE",
        "REFERENCES", "REPEATABLE", "RESTORE", "RESTRICT", "RETURN", "REVOKE", "RIGHT", "ROLLBACK", "ROWCOUNT",
        "ROWGUIDCOL", "RULE", "SAVE", "SCHEMA", "SECURITYAUDIT", "SELECT", "SEMANTICKEYPHRASETABLE",
        "SEMANTICSIMILARITYDETAILSTABLE", "SEMANTICSIMILARITYTABLE", "SESSION_USER", "SET", "SETUSER", "SHUTDOWN",
        "SOME", "STATISTICS", "SYSTEM_USER", "TABLE", "TABLESAMPLE", "TEXTSIZE", "THEN", "TO", "TOP", "TRAN",
        "TRANSACTION", "TRIGGER", "TRUNCATE", "TSEQUAL", "UNION", "UNIQUE", "UNPIVOT", "UPDATE", "UPDATETEXT", "USE",
        "USER", "USING", "VALUES", "VARYING", "VIEW", "WAITFOR", "WHEN", "WHERE", "WHILE", "WITH", "WITHIN GROUP",
        "WRITETEXT", "XACT_ABORT", "XLOCK");

    public SqlserverDialectImpl() {
        this(LimitOffsetProcessor.SQLSERVER);
    }

    public SqlserverDialectImpl(LimitOffsetProcessor limitOffsetProcessor) {
        this(new KeywordWrap(true, false, keywords, "[", "]"), limitOffsetProcessor);
    }

    public SqlserverDialectImpl(KeywordWrap keywordWrap, LimitOffsetProcessor limitOffsetProcessor) {
        super(keywordWrap, limitOffsetProcessor);
    }

    @Override
    public String wrap(String keyword) {
        return ASTERISK.equals(keyword) ? keyword : keywordWrap.wrap4Sqlserver(keyword);
    }

    @Override
    public String buildSelectSql(QueryWrapper queryWrapper, List<QueryTable> contextTables) {
        List<String> endFragments = CPI.getEndFragments(queryWrapper);
        if (CollectionUtil.isEmpty(endFragments)) {
            return super.buildSelectSql(queryWrapper, contextTables);
        }

        boolean forUpdate = false;
        boolean nowait = false;
        for (String endFragment : endFragments) {
            String normalized = endFragment.trim().toUpperCase(Locale.ROOT);
            if (FOR_UPDATE.equals(normalized)) {
                forUpdate = true;
            } else if (FOR_UPDATE_NOWAIT.equals(normalized)) {
                forUpdate = true;
                nowait = true;
            }
        }
        if (!forUpdate) {
            return super.buildSelectSql(queryWrapper, contextTables);
        }

        // SQL Server 不支持 SELECT 末尾的 FOR UPDATE，改用表提示加更新锁。
        QueryWrapper queryWrapperWithoutForUpdate = queryWrapper.clone();
        List<String> remainingEndFragments = new ArrayList<>();
        for (String endFragment : endFragments) {
            String normalized = endFragment.trim().toUpperCase(Locale.ROOT);
            if (!FOR_UPDATE.equals(normalized) && !FOR_UPDATE_NOWAIT.equals(normalized)) {
                remainingEndFragments.add(endFragment);
            }
        }
        CPI.setEndFragments(queryWrapperWithoutForUpdate, remainingEndFragments);

        String sql = super.buildSelectSql(queryWrapperWithoutForUpdate, contextTables);
        return appendLockHint(sql, queryWrapper, nowait ? LOCK_HINT_NOWAIT : LOCK_HINT);
    }

    private String appendLockHint(String sql, QueryWrapper queryWrapper, String lockHint) {
        String result = sql;
        List<QueryTable> queryTables = CPI.getQueryTables(queryWrapper);
        if (CollectionUtil.isNotEmpty(queryTables)) {
            StringBuilder fromClause = new StringBuilder();
            StringBuilder hintedFromClause = new StringBuilder();
            for (int i = 0; i < queryTables.size(); i++) {
                if (i > 0) {
                    fromClause.append(", ");
                    hintedFromClause.append(", ");
                }
                QueryTable table = queryTables.get(i);
                String tableSql = table.toSql(this, OperateType.SELECT);
                fromClause.append(tableSql);
                hintedFromClause.append(tableSql);
                if (!(table instanceof SelectQueryTable)) {
                    hintedFromClause.append(lockHint);
                }
            }
            result = result.replace(" FROM " + fromClause, " FROM " + hintedFromClause);
        }
        List<QueryTable> joinTables = CPI.getJoinTables(queryWrapper);
        if (CollectionUtil.isNotEmpty(joinTables)) {
            for (QueryTable table : joinTables) {
                if (table instanceof SelectQueryTable) {
                    continue;
                }
                String tableSql = table.toSql(this, OperateType.SELECT);
                result = result.replace(" JOIN " + tableSql, " JOIN " + tableSql + lockHint);
            }
        }
        return result;
    }
}

