package com.chatapp.client.ui.components;

import com.chatapp.client.ui.UiTheme;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.function.Consumer;

public class EmojiPickerPopup {
    private static final String[] EMOJIS = {
            "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇",
            "🙂", "🙃", "😉", "😌", "😍", "🥰", "😘", "😗", "😙", "😚",
            "😋", "😛", "😝", "😜", "🤪", "🤨", "🧐", "🤓", "😎", "🥳",
            "😏", "😒", "😞", "😔", "😟", "😕", "🙁", "☹️", "😣", "😖",
            "😫", "😩", "🥺", "😢", "😭", "😤", "😠", "😡", "🤬", "🤯",
            "😳", "🥵", "🥶", "😱", "😨", "😰", "😥", "😓", "🤗", "🤔",
            "🤭", "🤫", "🤥", "😶", "😐", "😑", "😬", "🙄", "😯", "😦",
            "😧", "😮", "😲", "🥱", "😴", "🤤", "😪", "😵", "🤐", "🥴",
            "👍", "👎", "👌", "✌️", "🤞", "🤟", "🤘", "🤙", "👈", "👉",
            "👆", "👇", "☝️", "✋", "🤚", "🖐", "🖖", "👋", "🤝", "🙏",
            "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "💔", "❣️",
            "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟", "✨", "⭐",
            "🔥", "🎉", "🎊", "🎁", "🌹", "🌸", "🌺", "🍀", "☀️", "🌙",
            "☕", "🍕", "🍔", "🍟", "🍰", "🎂", "🍺", "🥂", "⚽", "🏆"
    };

    private final JPopupMenu popup = new JPopupMenu();
    private final Consumer<String> onEmoji;
    private final Consumer<String> onSticker;

    public EmojiPickerPopup(Consumer<String> onEmoji, Consumer<String> onSticker) {
        this.onEmoji = onEmoji;
        this.onSticker = onSticker;
        popup.setLayout(new java.awt.BorderLayout());
        popup.setBorder(BorderFactory.createLineBorder(UiTheme.border(), 1, true));
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UiTheme.FONT);
        tabs.addTab("Cảm xúc", buildEmojiPanel());
        tabs.addTab("Nhãn dán", buildStickerPanel());
        tabs.setPreferredSize(new Dimension(374, 330));
        popup.add(tabs, java.awt.BorderLayout.CENTER);
    }

    private JScrollPane buildEmojiPanel() {
        JPanel grid = new JPanel(new GridLayout(0, 8, 2, 2));
        grid.setBackground(UiTheme.panel());
        grid.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        for (String emoji : EMOJIS) {
            JButton button = new JButton(emoji);
            button.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 22));
            button.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
            button.setContentAreaFilled(false);
            button.setFocusPainted(false);
            button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            button.addActionListener(e -> {
                popup.setVisible(false);
                onEmoji.accept(emoji);
            });
            grid.add(button);
        }
        JScrollPane scroll = new JScrollPane(grid);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        return scroll;
    }

    private JScrollPane buildStickerPanel() {
        JPanel grid = new JPanel(new GridLayout(0, 3, 8, 8));
        grid.setBackground(UiTheme.panel());
        grid.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        for (int i = 1; i <= 8; i++) {
            String id = "sticker_" + i;
            JButton button = new JButton();
            try (InputStream stream = getClass().getResourceAsStream("/stickers/" + id + ".png")) {
                if (stream != null) {
                    BufferedImage image = ImageIO.read(stream);
                    if (image != null) {
                        button.setIcon(new ImageIcon(image.getScaledInstance(92, 92, java.awt.Image.SCALE_SMOOTH)));
                    }
                }
            } catch (Exception ignored) {
            }
            button.setPreferredSize(new Dimension(100, 100));
            button.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
            button.setContentAreaFilled(false);
            button.setFocusPainted(false);
            button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            button.addActionListener(e -> {
                popup.setVisible(false);
                onSticker.accept(id);
            });
            grid.add(button);
        }
        JScrollPane scroll = new JScrollPane(grid);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        return scroll;
    }

    public void show(Component anchor, int x, int y) {
        popup.show(anchor, x, y);
    }

    public void showAbove(Component anchor) {
        popup.show(anchor, 0, -340);
    }
}
