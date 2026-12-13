package com.chatapp.client.ui.components;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** Small resolution independent icons, drawn using the current component foreground. */
public final class UiIcon implements Icon {
    private final String name;
    private final int size;

    public UiIcon(String name, int size) {
        this.name = name;
        this.size = size;
    }

    @Override public int getIconWidth() { return size; }
    @Override public int getIconHeight() { return size; }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            g.scale(size / 24.0, size / 24.0);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(component.getForeground() == null ? Color.GRAY : component.getForeground());
            switch (name) {
                case "messages" -> {
                    g.drawRoundRect(3, 4, 18, 14, 5, 5);
                    g.drawLine(7, 18, 5, 21); g.drawLine(5, 21, 11, 18);
                    g.drawLine(7, 9, 17, 9); g.drawLine(7, 13, 14, 13);
                }
                case "contacts" -> {
                    g.drawOval(8, 3, 8, 8);
                    g.drawArc(4, 12, 16, 12, 0, 180);
                }
                case "activity" -> {
                    g.drawOval(3, 3, 18, 18);
                    g.drawLine(12, 7, 12, 12); g.drawLine(12, 12, 16, 14);
                }
                case "settings" -> {
                    g.drawOval(9, 9, 6, 6);
                    g.drawOval(4, 4, 16, 16);
                    g.drawLine(12, 1, 12, 4); g.drawLine(12, 20, 12, 23);
                    g.drawLine(1, 12, 4, 12); g.drawLine(20, 12, 23, 12);
                }
                case "theme" -> {
                    g.drawArc(4, 2, 17, 19, 60, 245);
                    g.drawLine(15, 3, 18, 5);
                }
                case "logout" -> {
                    g.drawRoundRect(3, 3, 11, 18, 2, 2);
                    g.drawLine(10, 12, 21, 12); g.drawLine(17, 8, 21, 12); g.drawLine(17, 16, 21, 12);
                }
                case "image" -> {
                    g.drawRoundRect(2, 3, 20, 18, 3, 3);
                    g.drawOval(15, 6, 3, 3);
                    g.drawLine(4, 18, 9, 12); g.drawLine(9, 12, 13, 16);
                    g.drawLine(13, 16, 16, 13); g.drawLine(16, 13, 21, 18);
                }
                case "file" -> {
                    g.drawLine(8, 13, 15, 6); g.drawLine(15, 6, 19, 10);
                    g.drawLine(19, 10, 10, 19); g.drawArc(5, 14, 9, 8, 130, 240);
                    g.drawArc(12, 4, 9, 8, -60, 240);
                }
                case "search" -> {
                    g.drawOval(3, 3, 13, 13); g.drawLine(15, 15, 22, 22);
                }
                case "info" -> {
                    g.drawOval(2, 2, 20, 20); g.fillOval(11, 6, 2, 2);
                    g.drawLine(12, 11, 12, 17);
                }
                case "microphone" -> {
                    g.drawRoundRect(9, 3, 6, 12, 6, 6);
                    g.drawArc(5, 8, 14, 11, 180, 180);
                    g.drawLine(12, 19, 12, 22); g.drawLine(8, 22, 16, 22);
                }
                default -> g.drawOval(5, 5, 14, 14);
            }
        } finally {
            g.dispose();
        }
    }
}
