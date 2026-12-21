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
package com.mybatisflex.core.mybatis;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.FlexGlobalConfig;
import com.mybatisflex.core.query.QueryChain;
import com.mybatisflex.core.table.TableInfoFactory;
import com.mybatisflex.coretest.Article;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.ExecutorType;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Regression coverage for issue #264: when a new Spring test context rebuilds the
 * default SqlSessionFactory in the same JVM, QueryChain.of(Entity.class) must not keep
 * using the previous context's SqlSessionFactory (whose Hikari pool is closed).
 */
public class QueryChainConfigurationReloadTest {

    private static final String ENVIRONMENT_ID = "mybatis-flex-reload-test";

    private FlexGlobalConfig originalDefaultConfig;
    private ConcurrentHashMap<String, FlexGlobalConfig> originalGlobalConfigs;
    private Map<Class<?>, Class<?>> originalEntityMappers;
    private Map<String, Map<Class<?>, Object>> originalMapperObjects;

    @Before
    public void setUp() throws Exception {
        originalDefaultConfig = FlexGlobalConfig.getDefaultConfig();
        originalGlobalConfigs = new ConcurrentHashMap<>(FlexGlobalConfig.getGlobalConfigs());
        originalEntityMappers = snapshotField(Mappers.class, "ENTITY_MAPPER_MAP");
        originalMapperObjects = snapshotField(Mappers.class, "MAPPER_OBJECTS_OF_ENV");

        restoreField(Mappers.class, "ENTITY_MAPPER_MAP", new ConcurrentHashMap<>());
        restoreField(Mappers.class, "MAPPER_OBJECTS_OF_ENV", new ConcurrentHashMap<>());
        FlexGlobalConfig.getGlobalConfigs().clear();
        FlexGlobalConfig.setDefaultConfig(new FlexGlobalConfig());
        FlexGlobalConfig.getDefaultConfig().setPrintBanner(false);
        TableInfoFactory.clear();
    }

    @After
    public void tearDown() throws Exception {
        TableInfoFactory.clear();
        FlexGlobalConfig.setDefaultConfig(originalDefaultConfig);
        FlexGlobalConfig.setGlobalConfigs(originalGlobalConfigs);
        restoreField(Mappers.class, "ENTITY_MAPPER_MAP", originalEntityMappers);
        restoreField(Mappers.class, "MAPPER_OBJECTS_OF_ENV", originalMapperObjects);
    }

    @Test
    public void rebuildingDefaultSqlSessionFactoryUpdatesDefaultConfig() {
        FlexConfiguration firstConfiguration = new FlexConfiguration(new Environment(ENVIRONMENT_ID,
            new JdbcTransactionFactory(), mockDataSource()));
        SqlSessionFactory firstFactory = new FlexSqlSessionFactoryBuilder().build(firstConfiguration);
        Assert.assertSame(firstFactory, FlexGlobalConfig.getDefaultConfig().getSqlSessionFactory());

        FlexConfiguration secondConfiguration = new FlexConfiguration(new Environment(ENVIRONMENT_ID,
            new JdbcTransactionFactory(), mockDataSource()));
        SqlSessionFactory secondFactory = new FlexSqlSessionFactoryBuilder().build(secondConfiguration);

        Assert.assertNotSame(firstFactory, secondFactory);
        Assert.assertSame("Default config must point at the latest context factory",
            secondFactory, FlexGlobalConfig.getDefaultConfig().getSqlSessionFactory());
        Assert.assertSame(secondConfiguration, FlexGlobalConfig.getDefaultConfig().getConfiguration());
    }

    @Test
    public void cachedQueryChainUsesReplacementSqlSessionFactory() {
        AtomicInteger firstOpens = new AtomicInteger();
        AtomicInteger secondOpens = new AtomicInteger();
        AtomicBoolean firstClosed = new AtomicBoolean();
        FlexConfiguration configuration = new FlexConfiguration(new Environment(ENVIRONMENT_ID,
            new JdbcTransactionFactory(), mockDataSource()));

        SqlSessionFactory firstFactory = mockSessionFactory(configuration, firstOpens, firstClosed);
        SqlSessionFactory secondFactory = mockSessionFactory(configuration, secondOpens, new AtomicBoolean());

        FlexGlobalConfig defaultConfig = FlexGlobalConfig.getDefaultConfig();
        defaultConfig.setConfiguration(configuration);
        defaultConfig.setSqlSessionFactory(firstFactory);

        Mappers.addMapping(Article.class, ReloadMapper.class);
        TableInfoFactory.ofMapperClass(ReloadMapper.class);

        QueryChain<Article> firstChain = QueryChain.of(Article.class);
        Assert.assertTrue(firstChain.list().isEmpty());
        Assert.assertEquals(1, firstOpens.get());

        // Simulate the first Spring context closing: its Hikari datasource is closed.
        firstClosed.set(true);

        // A second context rebuilt the default SqlSessionFactory, but QueryChain.of(Class)
        // uses the cached mapper proxy from Mappers.
        defaultConfig.setSqlSessionFactory(secondFactory);
        QueryChain<Article> secondChain = QueryChain.of(Article.class);
        Assert.assertTrue(secondChain.list().isEmpty());

        Assert.assertEquals("Cached mapper must resolve the current default SqlSessionFactory",
            1, secondOpens.get());
    }

    public interface ReloadMapper extends BaseMapper<Article> {
    }

    private static DataSource mockDataSource() {
        return (DataSource) Proxy.newProxyInstance(QueryChainConfigurationReloadTest.class.getClassLoader(),
            new Class<?>[]{DataSource.class}, (proxy, method, args) -> null);
    }

    private static SqlSessionFactory mockSessionFactory(FlexConfiguration configuration,
                                                       AtomicInteger opens, AtomicBoolean closed) {
        return (SqlSessionFactory) Proxy.newProxyInstance(QueryChainConfigurationReloadTest.class.getClassLoader(),
            new Class<?>[]{SqlSessionFactory.class}, (proxy, method, args) -> {
                if ("getConfiguration".equals(method.getName())) {
                    return configuration;
                }
                if ("openSession".equals(method.getName())
                    && args != null && args.length == 2 && args[0] == ExecutorType.SIMPLE) {
                    if (closed.get()) {
                        throw new IllegalStateException("HikariDataSource (HikariPool-12) has been closed");
                    }
                    opens.incrementAndGet();
                    return mockSession();
                }
                return null;
            });
    }

    private static SqlSession mockSession() {
        return (SqlSession) Proxy.newProxyInstance(QueryChainConfigurationReloadTest.class.getClassLoader(),
            new Class<?>[]{SqlSession.class}, (proxy, method, args) -> {
                if ("getMapper".equals(method.getName())) {
                    return mockMapper();
                }
                return null;
            });
    }

    private static ReloadMapper mockMapper() {
        return (ReloadMapper) Proxy.newProxyInstance(QueryChainConfigurationReloadTest.class.getClassLoader(),
            new Class<?>[]{ReloadMapper.class}, (proxy, method, args) -> {
                if ("selectListByQuery".equals(method.getName())) {
                    return Collections.emptyList();
                }
                if ("toString".equals(method.getName())) {
                    return "ReloadMapper";
                }
                return null;
            });
    }

    @SuppressWarnings("unchecked")
    private static <T> T snapshotField(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return (T) new ConcurrentHashMap<>((Map<?, ?>) field.get(null));
    }

    private static void restoreField(Class<?> type, String name, Map<?, ?> value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        Map<Object, Object> target = (Map<Object, Object>) field.get(null);
        target.clear();
        target.putAll((Map<?, ?>) value);
    }
}
