package com.maoyu.qqneko.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * 薄薄一层反射工具。QQ 的内部类型没法直接编译依赖，全部走这里。
 * 找不到方法时返回 null（查询类）或抛 RuntimeException（调用类），两种情况分开用。
 */
public final class Ref {

    private Ref() {
    }

    public static Class<?> find(String name) {
        try {
            return Class.forName(name, false, Neko.loader());
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean has(String name) {
        return find(name) != null;
    }

    /** 取类，取不到就抛，用于"缺了就干不下去"的地方 */
    public static Class<?> must(String name) throws ClassNotFoundException {
        return Class.forName(name, false, Neko.loader());
    }

    public static Object get(Object obj, String field) {
        if (obj == null) {
            return null;
        }
        for (Class<?> c = obj.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(field);
                f.setAccessible(true);
                return f.get(obj);
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    public static Object getStatic(String className, String field) {
        Class<?> c = find(className);
        if (c == null) {
            return null;
        }
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(field);
                f.setAccessible(true);
                return f.get(null);
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    public static boolean set(Object obj, String field, Object value) {
        if (obj == null) {
            return false;
        }
        for (Class<?> c = obj.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(field);
                f.setAccessible(true);
                f.set(obj, value);
                return true;
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable t) {
                return false;
            }
        }
        return false;
    }

    public static Object call(Object obj, String name, Object... args) {
        if (obj == null) {
            throw new RuntimeException("call " + name + ": receiver is null");
        }
        Method m = findMethod(obj.getClass(), name, types(args));
        if (m == null) {
            throw new RuntimeException("call " + name + ": method not found on " + obj.getClass().getName());
        }
        try {
            m.setAccessible(true);
            return m.invoke(obj, args);
        } catch (Throwable t) {
            Throwable cause = t.getCause() != null ? t.getCause() : t;
            throw new RuntimeException("call " + name + " failed: " + cause, cause);
        }
    }

    public static Object callStatic(String className, String name, Object... args) {
        Class<?> c = find(className);
        if (c == null) {
            throw new RuntimeException("callStatic " + className + "." + name + ": class not found");
        }
        Method m = findMethod(c, name, types(args));
        if (m == null) {
            throw new RuntimeException("callStatic " + className + "." + name + ": method not found");
        }
        try {
            m.setAccessible(true);
            return m.invoke(null, args);
        } catch (Throwable t) {
            Throwable cause = t.getCause() != null ? t.getCause() : t;
            throw new RuntimeException("callStatic " + name + " failed: " + cause, cause);
        }
    }

    /** 构造对象：按参数类型挑最合适的构造函数 */
    public static Object newInstance(String className, Object... args) {
        Class<?> c = find(className);
        if (c == null) {
            throw new RuntimeException("newInstance: class not found " + className);
        }
        Class<?>[] types = types(args);
        for (java.lang.reflect.Constructor<?> ctor : c.getDeclaredConstructors()) {
            if (match(ctor.getParameterTypes(), types)) {
                try {
                    ctor.setAccessible(true);
                    return ctor.newInstance(args);
                } catch (Throwable t) {
                    Throwable cause = t.getCause() != null ? t.getCause() : t;
                    throw new RuntimeException("newInstance failed: " + cause, cause);
                }
            }
        }
        throw new RuntimeException("newInstance: no matching constructor for " + className);
    }

    public static Method findMethod(Class<?> c, String name, Class<?>[] types) {
        List<Class<?>> chain = new ArrayList<>();
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            chain.add(k);
        }
        for (Class<?> k : chain) {
            Method best = null;
            for (Method m : k.getDeclaredMethods()) {
                if (!m.getName().equals(name)) {
                    continue;
                }
                if (match(m.getParameterTypes(), types)) {
                    if (best == null || m.getParameterCount() == types.length) {
                        best = m;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        for (Class<?> k : chain) {
            for (Class<?> itf : k.getInterfaces()) {
                Method m = findMethod(itf, name, types);
                if (m != null) {
                    return m;
                }
            }
        }
        return null;
    }

    private static boolean match(Class<?>[] params, Class<?>[] args) {
        if (params.length != args.length) {
            return false;
        }
        for (int i = 0; i < params.length; i++) {
            Class<?> p = box(params[i]);
            Class<?> a = args[i];
            if (a == null) {
                if (p.isPrimitive()) {
                    return false;
                }
                continue;
            }
            if (!p.isAssignableFrom(a) && !p.equals(a)) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> box(Class<?> c) {
        if (!c.isPrimitive()) {
            return c;
        }
        if (c == int.class) return Integer.class;
        if (c == long.class) return Long.class;
        if (c == boolean.class) return Boolean.class;
        if (c == byte.class) return Byte.class;
        if (c == short.class) return Short.class;
        if (c == float.class) return Float.class;
        if (c == double.class) return Double.class;
        if (c == char.class) return Character.class;
        return c;
    }

    public static Class<?>[] types(Object... args) {
        Class<?>[] t = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) {
            t[i] = args[i] == null ? null : args[i].getClass();
        }
        return t;
    }

    /** 列出类里所有方法签名，探针用 */
    public static String dumpMethods(Class<?> c) {
        StringBuilder sb = new StringBuilder();
        for (Method m : c.getDeclaredMethods()) {
            sb.append("  ");
            sb.append(Modifier.isStatic(m.getModifiers()) ? "static " : "");
            sb.append(m.getReturnType().getSimpleName()).append(' ').append(m.getName()).append('(');
            Class<?>[] ps = m.getParameterTypes();
            for (int i = 0; i < ps.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(ps[i].getSimpleName());
            }
            sb.append(")\n");
        }
        return sb.toString();
    }
}
