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
package com.mybatisflex.core.util;

import org.apache.ibatis.reflection.Reflector;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Type;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class Reflectors {

    private static final Constructor<Reflector> REFLECTOR_CONSTRUCTOR = findReflectorConstructor();
    private static final ConcurrentMap<Class<?>, Reflector> reflectorMap = new ConcurrentHashMap<>();

    public static Reflector of(Class<?> type) {
        return MapUtil.computeIfAbsent(reflectorMap, type, Reflectors::newReflector);
    }

    private static Constructor<Reflector> findReflectorConstructor() {
        try {
            return Reflector.class.getConstructor(Class.class);
        } catch (NoSuchMethodException ignored) {
            // MyBatis 3.6 replaced the Class parameter with Type.
            try {
                return Reflector.class.getConstructor(Type.class);
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException("No compatible MyBatis Reflector constructor found", e);
            }
        }
    }

    private static Reflector newReflector(Class<?> type) {
        try {
            return REFLECTOR_CONSTRUCTOR.newInstance(type);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new IllegalStateException("Unable to create MyBatis Reflector for " + type.getName(), cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to create MyBatis Reflector for " + type.getName(), e);
        }
    }
}
