package com.chatapp.common.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Application-layer control packet. The JSON representation of this object is
 * placed inside a length-prefixed JSON frame.
 */
public class Packet {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private PacketType type;
    private String requestId;
    private Map<String, Object> data = new LinkedHashMap<>();

    public Packet() {
    }

    public Packet(PacketType type) {
        this.type = type;
        this.requestId = UUID.randomUUID().toString();
    }

    public static Packet of(PacketType type) {
        return new Packet(type);
    }

    public static Packet of(PacketType type, String requestId) {
        Packet packet = new Packet(type);
        packet.requestId = requestId;
        return packet;
    }

    public Packet put(String key, Object value) {
        data.put(key, value);
        return this;
    }

    public boolean has(String key) {
        return data.containsKey(key) && data.get(key) != null;
    }

    public Object get(String key) {
        return data.get(key);
    }

    public String getString(String key) {
        Object value = data.get(key);
        return value == null ? null : String.valueOf(value);
    }

    public String getString(String key, String fallback) {
        String value = getString(key);
        return value == null ? fallback : value;
    }

    public long getLong(String key) {
        Object value = data.get(key);
        if (value == null) return 0L;
        if (value instanceof Number number) return number.longValue();
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    public long getLong(String key, long fallback) {
        return has(key) ? getLong(key) : fallback;
    }

    public int getInt(String key) {
        return (int) getLong(key);
    }

    public int getInt(String key, int fallback) {
        return has(key) ? getInt(key) : fallback;
    }

    public boolean getBoolean(String key) {
        Object value = data.get(key);
        if (value instanceof Boolean bool) return bool;
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    public <T> T getObject(String key, Class<T> type) {
        Object value = data.get(key);
        if (value == null) return null;
        if (type.isInstance(value)) return type.cast(value);
        return GSON.fromJson(GSON.toJson(value), type);
    }

    public java.util.List<Long> getLongList(String key) {
        java.util.List<Long> result = new java.util.ArrayList<>();
        Object value = data.get(key);
        if (value instanceof java.util.Collection<?> collection) {
            for (Object item : collection) {
                if (item instanceof Number number) result.add(number.longValue());
                else if (item != null) {
                    try {
                        result.add(Long.parseLong(String.valueOf(item)));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return result;
    }

    public java.util.List<String> getStringList(String key) {
        java.util.List<String> result = new java.util.ArrayList<>();
        Object value = data.get(key);
        if (value instanceof java.util.Collection<?> collection) {
            for (Object item : collection) if (item != null) result.add(String.valueOf(item));
        }
        return result;
    }

    public <T> java.util.List<T> getList(String key, Class<T> itemType) {
        Object value = data.get(key);
        if (value == null) return new java.util.ArrayList<>();
        java.lang.reflect.Type listType = com.google.gson.reflect.TypeToken
                .getParameterized(java.util.List.class, itemType).getType();
        java.util.List<T> result = GSON.fromJson(GSON.toJson(value), listType);
        return result == null ? new java.util.ArrayList<>() : result;
    }

    public <K, V> java.util.Map<K, V> getMap(String key, Class<K> keyType, Class<V> valueType) {
        Object value = data.get(key);
        if (value == null) return new java.util.LinkedHashMap<>();
        java.lang.reflect.Type mapType = com.google.gson.reflect.TypeToken
                .getParameterized(java.util.Map.class, keyType, valueType).getType();
        java.util.Map<K, V> result = GSON.fromJson(GSON.toJson(value), mapType);
        return result == null ? new java.util.LinkedHashMap<>() : result;
    }

    public java.util.Map<String, java.util.List<Long>> getLongListMap(String key) {
        java.util.Map<String, java.util.List<Long>> result = new java.util.LinkedHashMap<>();
        Object value = data.get(key);
        if (!(value instanceof java.util.Map<?, ?> map)) return result;
        for (java.util.Map.Entry<?, ?> entry : map.entrySet()) {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            if (entry.getValue() instanceof java.util.Collection<?> collection) {
                for (Object item : collection) {
                    if (item instanceof Number number) ids.add(number.longValue());
                    else if (item != null) {
                        try {
                            ids.add(Long.parseLong(String.valueOf(item)));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
            result.put(String.valueOf(entry.getKey()), ids);
        }
        return result;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static Packet fromJson(String json) {
        Packet packet = GSON.fromJson(json, Packet.class);
        if (packet == null) {
            throw new IllegalArgumentException("Empty packet");
        }
        if (packet.data == null) packet.data = new LinkedHashMap<>();
        return packet;
    }

    public PacketType getType() {
        return type;
    }

    public void setType(PacketType type) {
        this.type = type;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public Map<String, Object> getData() {
        return data;
    }

    public void setData(Map<String, Object> data) {
        this.data = data == null ? new LinkedHashMap<>() : data;
    }
}
