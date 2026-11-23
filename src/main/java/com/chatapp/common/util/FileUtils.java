package com.chatapp.common.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.DecimalFormat;
import java.util.Locale;
import java.util.UUID;

public final class FileUtils {
    private static final DecimalFormat SIZE_FORMAT = new DecimalFormat("0.#");

    private FileUtils() {
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return SIZE_FORMAT.format(kb) + " KB";
        double mb = kb / 1024.0;
        return SIZE_FORMAT.format(mb) + " MB";
    }

    public static String safeFileName(String original) {
        if (original == null || original.isBlank()) return "tep-tin";
        String name = Path.of(original).getFileName().toString();
        name = name.replaceAll("[\\r\\n\\t]", "_").replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (name.isBlank()) name = "tep-tin";
        if (name.length() > 120) {
            String ext = extension(name);
            name = name.substring(0, 100) + (ext.isEmpty() ? "" : "." + ext);
        }
        return name;
    }

    public static String uniqueStorageName(String original) {
        return UUID.randomUUID().toString().replace("-", "") + "_" + safeFileName(original);
    }

    public static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 || dot == name.length() - 1 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static String mimeType(Path path, String fallback) {
        try {
            String type = Files.probeContentType(path);
            return type == null ? fallback : type;
        } catch (IOException e) {
            return fallback;
        }
    }

    public static boolean isImage(String mimeType, String fileName) {
        if (mimeType != null && mimeType.toLowerCase(Locale.ROOT).startsWith("image/")) return true;
        String ext = extension(fileName == null ? "" : fileName);
        return ext.equals("png") || ext.equals("jpg") || ext.equals("jpeg") || ext.equals("gif")
                || ext.equals("webp") || ext.equals("bmp");
    }

    public static void ensureDirectories() throws IOException {
        Files.createDirectories(Constants.fileStorage());
        Files.createDirectories(Constants.avatarStorage());
        Files.createDirectories(Constants.tempStorage());
    }

    public static void copy(Path source, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public static byte[] readAll(Path path) throws IOException {
        return Files.readAllBytes(path);
    }

    public static String iconFor(String fileName, String mimeType) {
        String ext = extension(fileName == null ? "" : fileName);
        return switch (ext) {
            case "pdf" -> "PDF";
            case "doc", "docx" -> "DOC";
            case "xls", "xlsx" -> "XLS";
            case "ppt", "pptx" -> "PPT";
            case "zip", "rar", "7z" -> "ZIP";
            case "mp3", "wav", "m4a" -> "ÂM";
            case "mp4", "mov", "avi" -> "VID";
            default -> mimeType != null && mimeType.startsWith("image/") ? "ẢNH" : "TỆP";
        };
    }

    public static InputStream resource(String path) {
        return FileUtils.class.getResourceAsStream(path);
    }
}
