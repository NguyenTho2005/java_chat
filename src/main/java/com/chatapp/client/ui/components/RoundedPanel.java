package com.chatapp.client.ui.components;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

public class RoundedPanel extends JPanel {
    private Color fill;
    private Color borderColor;
    private int radius = 16;

    public RoundedPanel() {
        setOpaque(false);
    }

    public RoundedPanel(Color fill) {
        this();
        this.fill = fill;
    }

    public RoundedPanel setFill(Color fill) {
        this.fill = fill;
        repaint();
        return this;
    }

    public RoundedPanel setBorderColor(Color borderColor) {
        this.borderColor = borderColor;
        repaint();
        return this;
    }

    public RoundedPanel setRadius(int radius) {
        this.radius = radius;
        repaint();
        return this;
    }

    public Color getFill() {
        return fill;
    }

    public Color getBorderColor() {
        return borderColor;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (fill != null) {
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            }
            if (borderColor != null) {
                g.setColor(borderColor);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            }
        } finally {
            g.dispose();
        }
        super.paintComponent(graphics);
    }
}
