package com.cognicx.ivx.util;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class SingletonCache {
    private static SingletonCache instance = null;
    private final Map<String, Object> cache;

    private SingletonCache() {
        cache = new HashMap<>();
    }

    public static synchronized SingletonCache getInstance() {
        if (instance == null) {
            instance = new SingletonCache();
        }
        return instance;
    }

    public void put(String key, Object value) {
        cache.put(key, value);
    }

    public Object get(String key) {
        return cache.get(key);
    }

    public void remove(String key) {
        cache.remove(key);
    }

    public Map<String, Object> getAll() {
        return Collections.unmodifiableMap(cache);
    }
}
