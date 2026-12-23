package com.mybatisflex.core.query;

import com.mybatisflex.core.util.LambdaUtil;
import org.junit.Test;

import static org.junit.Assert.*;

public class Issue618Test {
    public static class Item {
        private Long id;

        public Long getId() {
            return id;
        }
    }

    @Test
    public void resolvesClassWithoutApplicationContextLoader() {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        try {
            thread.setContextClassLoader(new ClassLoader(null) { });
            assertSame(Item.class, LambdaUtil.getImplClass(Item::getId));
            assertEquals("id", LambdaUtil.getQueryColumn(Item::getId).getName());
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    @Test
    public void resolvesGetterWithNormalLoader() {
        assertSame(Item.class, LambdaUtil.getImplClass(Item::getId));
    }
}
