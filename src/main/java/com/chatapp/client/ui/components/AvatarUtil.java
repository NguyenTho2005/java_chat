package com.chatapp.client.ui.components;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AvatarUtil {
    private static final Map<String, ImageIcon> CACHE = new ConcurrentHashMap<>();
    private static final Color[] COLORS = {
            new Color(0x0068FF), new Color(0x7C3AED), new Color(0xDB2777), new Color(0x059669),
            new Color(0xD97706), new Color(0x0891B2), new Color(0xDC2626), new Color(0x4F46E5)
    };

    private AvatarUtil() {
    }

    public static ImageIcon avatar(com.chatapp.common.model.User user, int size) {
        if (user == null) return fallback("?", null, size);
        return avatar(user.displayName, user.avatarPath, user.avatarData, size);
    }

    public static ImageIcon avatar(String displayName, String avatarPath, String avatarData, int size) {
        String key = displayName + "|" + avatarPath + "|" + (avatarData == null ? "" : avatarData.hashCode()) + "|" + size;
        return CACHE.computeIfAbsent(key, k -> load(displayName, avatarPath, avatarData, size));
    }

    private static ImageIcon load(String displayName, String avatarPath, String avatarData, int size) {
        Image image = null;
        try {
            if (avatarData != null && avatarData.startsWith("data:")) {
                int comma = avatarData.indexOf(',');
                if (comma > 0) {
                    byte[] bytes = Base64.getDecoder().decode(avatarData.substring(comma + 1));
                    image = ImageIO.read(new ByteArrayInputStream(bytes));
                }
            }
            if (image == null && avatarPath != null && !avatarPath.isBlank()) {
                Path path = Path.of(avatarPath);
                if (Files.isRegularFile(path)) image = ImageIO.read(path.toFile());
            }
        } catch (Exception ignored) {
        }
        if (image == null) return fallback(displayName, null, size);
        return new ImageIcon(circle(image, size));
    }

    private static ImageIcon fallback(String displayName, Color ignored, int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = (Graphics2D) image.getGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int hash = displayName == null ? 0 : Math.abs(displayName.hashCode());
            Color color = COLORS[hash % COLORS.length];
            g.setColor(color);
            g.fillOval(0, 0, size, size);
            String initial = displayName == null || displayName.isBlank()
                    ? "?" : displayName.trim().substring(0, 1).toUpperCase();
            g.setColor(Color.WHITE);
            g.setFont(new Font("SansSerif", Font.BOLD, Math.max(10, (int) (size * 0.42))));
            FontMetrics metrics = g.getFontMetrics();
            int x = (size - metrics.stringWidth(initial)) / 2;
            int y = (size - metrics.getHeight()) / 2 + metrics.getAscent();
            g.drawString(initial, x, y);
        } finally {
            g.dispose();
        }
        return new ImageIcon(image);
    }

    public static BufferedImage circle(Image image, int size) {
        BufferedImage output = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = (Graphics2D) output.getGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setClip(new Ellipse2D.Float(0, 0, size, size));
            int srcW = image.getWidth(null);
            int srcH = image.getHeight(null);
            double scale = Math.max(size / (double) srcW, size / (double) srcH);
            int w = (int) Math.ceil(srcW * scale);
            int h = (int) Math.ceil(srcH * scale);
            g.drawImage(image, (size - w) / 2, (size - h) / 2, w, h, null);
        } finally {
            g.dispose();
        }
        return output;
    }

    public static BufferedImage scaled(File file, int maxWidth, int maxHeight) {
        try {
            BufferedImage source = ImageIO.read(file);
            if (source == null) return null;
            double scale = Math.min(maxWidth / (double) source.getWidth(), maxHeight / (double) source.getHeight());
            scale = Math.min(scale, 1.0);
            int w = Math.max(1, (int) (source.getWidth() * scale));
            int h = Math.max(1, (int) (source.getHeight() * scale));
            BufferedImage output = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = output.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.drawImage(source, 0, 0, w, h, null);
            } finally {
                g.dispose();
            }
            return output;
        } catch (Exception e) {
            return null;
        }
    }

    public static BufferedImage cover(File file, int width, int height) {
        try {
            BufferedImage source = ImageIO.read(file);
            if (source == null) return null;
            BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = output.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                double scale = Math.max(width / (double) source.getWidth(), height / (double) source.getHeight());
                int w = (int) Math.ceil(source.getWidth() * scale);
                int h = (int) Math.ceil(source.getHeight() * scale);
                g.drawImage(source, (width - w) / 2, (height - h) / 2, w, h, null);
            } finally {
                g.dispose();
            }
            return output;
        } catch (Exception e) {
            return null;
        }
    }

    public static void drawOnlineDot(Graphics2D g, int x, int y, int size, boolean online, Color background) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(background);
        g.fillOval(x - 2, y - 2, size + 4, size + 4);
        g.setColor(online ? new Color(0x22C55E) : new Color(0x9CA3AF));
        g.fillOval(x, y, size, size);
    }

    public static void clearCache() {
        CACHE.clear();
    }
}
