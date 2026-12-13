package com.chatapp.client.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.JScrollPane;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import java.awt.Component;
import java.awt.Container;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Window;
import java.util.prefs.Preferences;

public final class UiTheme {
    private static boolean dark;
    private static final Preferences PREFS = Preferences.userNodeForPackage(UiTheme.class);
    public static final Color ACCENT = new Color(0x2563EB);
    public static final Color ACCENT_LIGHT = new Color(0x3B82F6);
    public static final Color GREEN = new Color(0x22C55E);
    public static final Color RED = new Color(0xEF4444);
    public static final Color AMBER = new Color(0xF59E0B);
    public static final Font FONT = new Font("SansSerif", Font.PLAIN, 14);
    public static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 12);
    public static final Font FONT_BOLD = new Font("SansSerif", Font.BOLD, 14);
    public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 22);

    private UiTheme() {
    }

    public static void install() {
        dark = PREFS.getBoolean("dark", false);
        apply(dark);
    }

    public static void apply(boolean darkMode) {
        boolean oldMode = dark;
        dark = darkMode;
        try {
            UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
        } catch (Exception ignored) {
        }
        UIManager.put("defaultFont", FONT);
        UIManager.put("Component.arc", 14);
        UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("ScrollBar.width", 9);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.trackArc", 999);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("ScrollBar.track", dark ? new Color(0x202226) : new Color(0xF1F2F4));
        UIManager.put("ScrollBar.thumb", dark ? new Color(0x4A4D54) : new Color(0xC9CDD4));
        UIManager.put("TextField.placeholderForeground", muted());
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Panel.background", panel());
        UIManager.put("OptionPane.background", panel());
        UIManager.put("Table.background", panel());
        UIManager.put("Table.alternateRowColor", dark ? new Color(0x25272B) : new Color(0xF7F9FC));
        UIManager.put("Table.selectionBackground", alpha(ACCENT, 50));
        UIManager.put("Table.selectionForeground", text());
        UIManager.put("TableHeader.background", sidebar());
        UIManager.put("TableHeader.foreground", muted());
        UIManager.put("List.background", panel());
        UIManager.put("List.foreground", text());
        UIManager.put("ToolTip.background", dark ? new Color(0x30343A) : new Color(0x30343A));
        UIManager.put("ToolTip.foreground", Color.WHITE);
        for (Window window : Window.getWindows()) {
            if (window == null) continue;
            javax.swing.SwingUtilities.updateComponentTreeUI(window);
            if (oldMode != darkMode) refreshTree(window, oldMode);
            window.invalidate();
            window.validate();
            window.repaint();
        }
        PREFS.putBoolean("dark", dark);
    }

    public static void toggle(Window... windows) {
        apply(!dark);
        for (Window window : windows) if (window != null) window.repaint();
    }

    public static boolean isDark() {
        return dark;
    }

    public static Color panel() {
        return dark ? new Color(0x182235) : Color.WHITE;
    }

    public static Color sidebar() {
        return dark ? new Color(0x152034) : new Color(0xF8FAFC);
    }

    public static Color canvas() {
        return dark ? new Color(0x0F172A) : new Color(0xF5F7FB);
    }

    public static Color input() {
        return dark ? new Color(0x202C40) : new Color(0xF1F5F9);
    }

    public static Color bubbleOther() {
        return dark ? new Color(0x263449) : new Color(0xE9EEF5);
    }

    public static Color text() {
        return dark ? new Color(0xF1F5F9) : new Color(0x0F172A);
    }

    public static Color muted() {
        return dark ? new Color(0x94A3B8) : new Color(0x64748B);
    }

    public static Color border() {
        return dark ? new Color(0x334155) : new Color(0xE2E8F0);
    }

    public static Color hover() {
        return dark ? new Color(0x243249) : new Color(0xEFF6FF);
    }

    public static Color selected() {
        return dark ? new Color(0x1E3A5F) : new Color(0xDBEAFE);
    }

    public static Color bubbleSelfStart() {
        return dark ? new Color(0x2563EB) : new Color(0x2563EB);
    }

    public static Color bubbleSelfEnd() {
        return dark ? new Color(0x2563EB) : new Color(0x2563EB);
    }

    public static Color successText() {
        return dark ? new Color(0x4ADE80) : new Color(0x15803D);
    }

    public static Color errorText() {
        return dark ? new Color(0xF87171) : new Color(0xB91C1C);
    }

    public static Color accentText() {
        return dark ? new Color(0x93C5FD) : new Color(0x1D4ED8);
    }

    static void refreshTree(Component component, boolean oldMode) {
        Color background = translate(component.getBackground(), oldMode);
        Color foreground = translate(component.getForeground(), oldMode);
        if (background != null) component.setBackground(background);
        if (foreground != null && !Color.WHITE.equals(component.getForeground())) {
            component.setForeground(foreground);
        }
        if (component instanceof javax.swing.text.JTextComponent textComponent) {
            textComponent.setCaretColor(text());
            textComponent.setSelectionColor(selected());
            textComponent.setSelectedTextColor(text());
        }
        if (component instanceof JComponent swingComponent) {
            swingComponent.setBorder(translateBorder(swingComponent.getBorder(), oldMode));
            if (component instanceof JScrollPane scroll) {
                scroll.getViewport().setBackground(translate(scroll.getViewport().getBackground(), oldMode));
            }
            if (component instanceof com.chatapp.client.ui.components.RoundedPanel rounded) {
                rounded.setFill(translate(rounded.getFill(), oldMode));
                rounded.setBorderColor(translate(rounded.getBorderColor(), oldMode));
            }
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) refreshTree(child, oldMode);
        }
    }

    private static Border translateBorder(Border border, boolean oldMode) {
        if (border instanceof CompoundBorder compound) {
            return BorderFactory.createCompoundBorder(
                    translateBorder(compound.getOutsideBorder(), oldMode),
                    translateBorder(compound.getInsideBorder(), oldMode));
        }
        if (border instanceof MatteBorder matte) {
            var insets = matte.getBorderInsets();
            if (matte.getMatteColor() != null) return BorderFactory.createMatteBorder(
                    insets.top, insets.left, insets.bottom, insets.right,
                    translate(matte.getMatteColor(), oldMode));
        }
        if (border instanceof LineBorder line) {
            return BorderFactory.createLineBorder(translate(line.getLineColor(), oldMode),
                    line.getThickness(), line.getRoundedCorners());
        }
        return border;
    }

    private static Color translate(Color color, boolean oldMode) {
        if (color == null) return null;
        int value = color.getRGB() & 0xFFFFFF;
        int[][] pairs = oldMode ? new int[][] {
                {0x182235, 0xFFFFFF}, {0x152034, 0xF8FAFC},
                {0x0F172A, 0xF5F7FB}, {0x202C40, 0xF1F5F9},
                {0x263449, 0xE9EEF5}, {0xF1F5F9, 0x0F172A},
                {0x94A3B8, 0x64748B}, {0x334155, 0xE2E8F0},
                {0x243249, 0xEFF6FF}, {0x1E3A5F, 0xDBEAFE},
                {0x4ADE80, 0x15803D}, {0xF87171, 0xB91C1C},
                {0x93C5FD, 0x1D4ED8}
        } : new int[][] {
                {0xFFFFFF, 0x182235}, {0xF8FAFC, 0x152034},
                {0xF5F7FB, 0x0F172A}, {0xF1F5F9, 0x202C40},
                {0xE9EEF5, 0x263449}, {0x0F172A, 0xF1F5F9},
                {0x64748B, 0x94A3B8}, {0xE2E8F0, 0x334155},
                {0xEFF6FF, 0x243249}, {0xDBEAFE, 0x1E3A5F},
                {0x15803D, 0x4ADE80}, {0xB91C1C, 0xF87171},
                {0x1D4ED8, 0x93C5FD}
        };
        for (int[] pair : pairs) {
            if (value == pair[0]) return new Color((color.getAlpha() << 24) | pair[1], true);
        }
        return color;
    }

    public static Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    public static JButton primaryButton(String text) {
        JButton button = new JButton(text);
        stylePrimary(button);
        return button;
    }

    public static JButton ghostButton(String text) {
        JButton button = new JButton(text);
        styleGhost(button);
        return button;
    }

    public static void stylePrimary(JButton button) {
        button.setFont(FONT_BOLD);
        button.setForeground(Color.WHITE);
        button.setBackground(ACCENT);
        button.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        button.setFocusPainted(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty("JButton.buttonType", "roundRect");
    }

    public static void styleGhost(JButton button) {
        button.setFont(FONT);
        button.setForeground(text());
        button.setBackground(panel());
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(border(), 1, true),
                BorderFactory.createEmptyBorder(8, 14, 8, 14)));
        button.setFocusPainted(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty("JButton.buttonType", "roundRect");
    }

    public static void styleIcon(JButton button, String tooltip) {
        button.setToolTipText(tooltip);
        button.setFont(new Font("SansSerif", Font.PLAIN, 18));
        button.setForeground(text());
        button.setBackground(panel());
        button.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        button.setFocusPainted(true);
        button.setContentAreaFilled(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty("JButton.buttonType", "toolBarButton");
    }

    public static void styleTextInput(JComponent component) {
        component.setFont(FONT);
        component.setBackground(input());
        component.setForeground(text());
        component.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(border(), 1, true),
                BorderFactory.createEmptyBorder(9, 12, 9, 12)));
    }

    public static void applyWindowDefaults(Window window) {
        window.setBackground(canvas());
        if (window instanceof javax.swing.JFrame frame) {
            frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        }
    }
}
