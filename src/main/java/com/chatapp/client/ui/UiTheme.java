package com.chatapp.client.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Window;
import java.util.prefs.Preferences;

public final class UiTheme {
    private static boolean dark;
    private static final Preferences PREFS = Preferences.userNodeForPackage(UiTheme.class);
    public static final Color ACCENT = new Color(0x0068FF);
    public static final Color ACCENT_LIGHT = new Color(0x2F8CFF);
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
        return dark ? new Color(0x1E1F22) : Color.WHITE;
    }

    public static Color sidebar() {
        return dark ? new Color(0x18191C) : new Color(0xF7F8FA);
    }

    public static Color canvas() {
        return dark ? new Color(0x141517) : new Color(0xF4F6F9);
    }

    public static Color input() {
        return dark ? new Color(0x26282C) : new Color(0xF0F2F5);
    }

    public static Color bubbleOther() {
        return dark ? new Color(0x2A2D32) : new Color(0xEEF1F5);
    }

    public static Color text() {
        return dark ? new Color(0xE9EBEF) : new Color(0x14171C);
    }

    public static Color muted() {
        return dark ? new Color(0x9AA0A9) : new Color(0x6B7280);
    }

    public static Color border() {
        return dark ? new Color(0x303238) : new Color(0xE4E7EC);
    }

    public static Color hover() {
        return dark ? new Color(0x26292E) : new Color(0xEDF1F7);
    }

    public static Color selected() {
        return dark ? new Color(0x1D3557) : new Color(0xE7F0FF);
    }

    public static Color bubbleSelfStart() {
        return dark ? new Color(0x0B63D8) : new Color(0x0068FF);
    }

    public static Color bubbleSelfEnd() {
        return dark ? new Color(0x2D8CF0) : new Color(0x2F8CFF);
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
        button.setFocusPainted(false);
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
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty("JButton.buttonType", "roundRect");
    }

    public static void styleIcon(JButton button, String tooltip) {
        button.setToolTipText(tooltip);
        button.setFont(new Font("SansSerif", Font.PLAIN, 18));
        button.setForeground(text());
        button.setBackground(panel());
        button.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        button.setFocusPainted(false);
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
