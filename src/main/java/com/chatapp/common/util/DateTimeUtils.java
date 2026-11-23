package com.chatapp.common.util;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class DateTimeUtils {
    private static final DateTimeFormatter SQL_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private DateTimeUtils() {
    }

    public static String nowSql() {
        return LocalDateTime.now(ZoneOffset.UTC).format(SQL_FORMAT);
    }

    public static Instant parseSql(String value) {
        if (value == null || value.isBlank()) return Instant.EPOCH;
        try {
            return LocalDateTime.parse(value, SQL_FORMAT).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException e) {
            try {
                return Instant.parse(value);
            } catch (DateTimeParseException ignored) {
                return Instant.EPOCH;
            }
        }
    }

    public static String relative(String sqlDateTime) {
        Instant instant = parseSql(sqlDateTime);
        if (instant.equals(Instant.EPOCH)) return "";
        LocalDateTime time = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
        LocalDate today = LocalDate.now();
        Duration elapsed = Duration.between(instant, Instant.now());
        if (elapsed.isNegative() || elapsed.toMinutes() < 1) return "Vừa xong";
        if (elapsed.toHours() < 1) return elapsed.toMinutes() + " phút";
        if (time.toLocalDate().equals(today)) return time.format(TIME);
        if (time.toLocalDate().equals(today.minusDays(1))) return "Hôm qua";
        if (time.getYear() == today.getYear()) return time.format(DATE).substring(0, 5);
        return time.format(DATE);
    }

    public static String full(String sqlDateTime) {
        Instant instant = parseSql(sqlDateTime);
        if (instant.equals(Instant.EPOCH)) return "";
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(DATE_TIME);
    }

    public static String time(String sqlDateTime) {
        Instant instant = parseSql(sqlDateTime);
        if (instant.equals(Instant.EPOCH)) return "";
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault()).format(TIME);
    }

    public static String lastSeen(String sqlDateTime) {
        Instant instant = parseSql(sqlDateTime);
        if (instant.equals(Instant.EPOCH)) return "Ngoại tuyến";
        return "Hoạt động " + relative(sqlDateTime).toLowerCase();
    }

    public static String duration(int seconds) {
        int minutes = seconds / 60;
        int rest = seconds % 60;
        return String.format("%d:%02d", minutes, rest);
    }
}
