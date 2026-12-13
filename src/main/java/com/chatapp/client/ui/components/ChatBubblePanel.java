package com.chatapp.client.ui.components;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.common.model.Attachment;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.util.DateTimeUtils;
import com.chatapp.common.util.FileUtils;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import javax.swing.JTextArea;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ChatBubblePanel extends JPanel {
    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    public interface Actions {
        void reply(Message message);

        void react(Message message, String reaction);

        void recall(Message message);

        void delete(Message message);

        void forward(Message message);

        void download(Message message, Attachment attachment, boolean saveToDownloads);

        void openImage(Message message, Attachment attachment, File file);
    }

    private static final Map<String, String> REACTION_EMOJI = new LinkedHashMap<>();
    private static final Map<String, String> REACTION_NAME = new LinkedHashMap<>();
    private static final Map<String, ImageIcon> STICKER_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    static {
        REACTION_EMOJI.put("LIKE", "👍");
        REACTION_EMOJI.put("LOVE", "❤️");
        REACTION_EMOJI.put("HAHA", "😂");
        REACTION_EMOJI.put("WOW", "😮");
        REACTION_EMOJI.put("SAD", "😢");
        REACTION_EMOJI.put("ANGRY", "😡");
        REACTION_NAME.put("LIKE", "Thích");
        REACTION_NAME.put("LOVE", "Yêu thích");
        REACTION_NAME.put("HAHA", "Haha");
        REACTION_NAME.put("WOW", "Ngạc nhiên");
        REACTION_NAME.put("SAD", "Buồn");
        REACTION_NAME.put("ANGRY", "Phẫn nộ");
    }

    private final Message message;
    private final boolean own;
    private final boolean grouped;
    private final User sender;
    private final User currentUser;
    private final File imageFile;
    private final File audioFile;
    private final Actions actions;
    private final JPanel container = new JPanel();
    private final JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
    private final JPanel bubble = new BubblePanel();

    public ChatBubblePanel(Message message, boolean own, boolean grouped, User sender, User currentUser,
                           File imageFile, File audioFile, Actions actions) {
        this.message = message;
        this.own = own;
        this.grouped = grouped;
        this.sender = sender;
        this.currentUser = currentUser;
        this.imageFile = imageFile;
        this.audioFile = audioFile;
        this.actions = actions;
        setOpaque(false);
        setLayout(new MigLayout("insets 1 14 1 14", "[]8[]", "[]"));
        if ("SYSTEM".equals(message.msgType)) {
            buildSystem();
            return;
        }
        JPanel avatarSlot = new JPanel(new MigLayout("insets 0", "[36!]", "[36!]"));
        avatarSlot.setOpaque(false);
        if (!own) {
            if (!grouped) {
                JLabel avatar = new JLabel(AvatarUtil.avatar(sender, 32));
                avatarSlot.add(avatar, "w 32!, h 32!, top");
            }
        }
        add(avatarSlot, "top");

        container.setOpaque(false);
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setAlignmentX(own ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);

        actionBar.setOpaque(false);
        actionBar.setVisible(false);
        actionBar.setAlignmentX(own ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
        buildActionBar();
        container.add(actionBar);
        container.add(Box.createVerticalStrut(1));

        bubble.setOpaque(false);
        bubble.setLayout(new MigLayout("insets 10 13 8 13, wrap 1", "[]", "[]"));
        bubble.setAlignmentX(own ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
        buildBubble();
        container.add(bubble);
        container.add(Box.createVerticalStrut(2));
        buildReactions();
        buildReceipts();

        add(container, own ? "pushx, alignx right, top" : "left, top");
        installHover(this);
        for (Component child : getComponents()) installHover(child);
    }

    private void buildSystem() {
        JLabel label = new JLabel("<html><div style='text-align:center'>" + escape(message.content == null ? "" : message.content)
                + "</div></html>", SwingConstants.CENTER);
        label.setFont(UiTheme.FONT_SMALL.deriveFont(Font.ITALIC));
        label.setForeground(UiTheme.muted());
        add(label, "span, center, growx, gaptop 4, gapbottom 4");
    }

    private void buildBubble() {
        if (!own && !grouped && sender != null) {
            JLabel name = new JLabel(sender.displayName);
            name.setFont(UiTheme.FONT_SMALL.deriveFont(Font.BOLD));
            name.setForeground(UiTheme.accentText());
            bubble.add(name);
        }
        if (message.recalled) {
            JLabel recalled = new JLabel("Tin nhắn đã được thu hồi");
            recalled.setFont(UiTheme.FONT_SMALL.deriveFont(Font.ITALIC));
            recalled.setForeground(own ? new Color(235, 242, 255) : UiTheme.muted());
            bubble.add(recalled);
            addFooter();
            return;
        }
        if (message.replyPreview != null && !message.replyPreview.isBlank()) {
            JPanel quote = new JPanel(new MigLayout("insets 5 8 5 8, fillx", "[]6[grow]", "[]"));
            quote.setOpaque(false);
            JPanel line = new JPanel();
            line.setBackground(own ? new Color(255, 255, 255, 170) : UiTheme.ACCENT);
            line.setPreferredSize(new Dimension(3, 30));
            quote.add(line, "w 3!, h 30!");
            JLabel quoteLabel = new JLabel("<html><div style='width:280px'>" + escape(message.replyPreview) + "</div></html>");
            quoteLabel.setFont(UiTheme.FONT_SMALL);
            quoteLabel.setForeground(own ? new Color(240, 246, 255) : UiTheme.muted());
            quote.add(quoteLabel, "growx");
            JPanel quoteWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            quoteWrap.setOpaque(true);
            quoteWrap.setBackground(own ? new Color(255, 255, 255, 28) : UiTheme.alpha(UiTheme.muted(), 25));
            quoteWrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            quoteWrap.add(quote);
            bubble.add(quoteWrap, "growx");
        }
        Attachment attachment = message.firstAttachment();
        switch (message.msgType) {
            case "TEXT" -> bubble.add(textLabel(message.content, own, 340));
            case "STICKER" -> bubble.add(buildSticker(), "alignx center");
            case "IMAGE" -> {
                bubble.add(buildImage(attachment), "alignx center");
                if (message.content != null && !message.content.isBlank()) {
                    bubble.add(textLabel(message.content, own, 300));
                }
            }
            case "FILE" -> {
                bubble.add(buildFile(attachment), "growx");
                if (message.content != null && !message.content.isBlank()) {
                    bubble.add(textLabel(message.content, own, 300));
                }
            }
            case "VOICE" -> bubble.add(buildVoice(attachment), "growx");
            default -> bubble.add(textLabel(message.content, own, 340));
        }
        addFooter();
    }

    private JComponent textLabel(String text, boolean own, int width) {
        String value = text == null ? "" : text;
        JTextArea area = new JTextArea(value);
        area.setFont(UiTheme.FONT);
        area.setForeground(own ? Color.WHITE : UiTheme.text());
        area.setOpaque(false);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(null);
        int naturalWidth = 0;
        for (String line : value.split("\n", -1)) {
            naturalWidth = Math.max(naturalWidth, area.getFontMetrics(area.getFont()).stringWidth(line));
        }
        int targetWidth = Math.max(12, Math.min(width, naturalWidth + 4));
        area.setSize(targetWidth, Short.MAX_VALUE);
        int height = area.getPreferredSize().height;
        area.setPreferredSize(new Dimension(targetWidth, Math.max(18, height)));
        return area;
    }

    private JComponent buildImage(Attachment attachment) {
        JPanel panel = new JPanel(new MigLayout("insets 0", "[grow]", "[]"));
        panel.setOpaque(false);
        if (imageFile != null && imageFile.exists()) {
            BufferedImage image = AvatarUtil.scaled(imageFile, 300, 220);
            if (image != null) {
                JLabel imageLabel = new JLabel(new ImageIcon(image));
                imageLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                imageLabel.setToolTipText("Nhấn để xem ảnh đầy đủ");
                imageLabel.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        actions.openImage(message, attachment, imageFile);
                    }
                });
                panel.add(imageLabel);
                return panel;
            }
        }
        JPanel placeholder = new JPanel(new MigLayout("insets 18 22, fill", "[center]", "[]4[]"));
        placeholder.setOpaque(false);
        placeholder.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JLabel icon = new JLabel("🖼");
        icon.setFont(new Font("SansSerif", Font.PLAIN, 32));
        icon.setHorizontalAlignment(SwingConstants.CENTER);
        placeholder.add(icon, "center, wrap");
        JLabel hint = new JLabel("Đang tải hình ảnh... Nhấn để tải lại");
        hint.setFont(UiTheme.FONT_SMALL);
        hint.setForeground(own ? new Color(240, 246, 255) : UiTheme.muted());
        placeholder.add(hint, "center");
        if (attachment != null) {
            MouseAdapter retry = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    actions.download(message, attachment, false);
                }
            };
            placeholder.addMouseListener(retry);
            icon.addMouseListener(retry);
            hint.addMouseListener(retry);
        }
        panel.add(placeholder);
        return panel;
    }

    private JComponent buildFile(Attachment attachment) {
        JPanel card = new JPanel(new MigLayout("insets 7 8, fillx", "[]10[grow]", "[]2[]"));
        card.setOpaque(true);
        card.setBackground(own ? new Color(255, 255, 255, 30) : UiTheme.alpha(UiTheme.muted(), 22));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        String name = attachment == null ? "Tệp tin" : attachment.fileName;
        String iconText = attachment == null ? "TỆP" : FileUtils.iconFor(attachment.fileName, attachment.mimeType);
        JLabel icon = new JLabel(iconText, SwingConstants.CENTER);
        icon.setOpaque(true);
        icon.setBackground(own ? new Color(255, 255, 255, 40) : UiTheme.ACCENT);
        icon.setForeground(Color.WHITE);
        icon.setFont(new Font("SansSerif", Font.BOLD, 10));
        icon.setPreferredSize(new Dimension(42, 42));
        card.add(icon, "span 1 2, w 42!, h 42!");
        JLabel nameLabel = new JLabel(truncate(name, 34));
        nameLabel.setFont(UiTheme.FONT_BOLD);
        nameLabel.setForeground(own ? Color.WHITE : UiTheme.text());
        card.add(nameLabel, "growx, wrap");
        JLabel sizeLabel = new JLabel(attachment == null ? "" : FileUtils.formatSize(attachment.fileSize)
                + " • Nhấn để tải xuống");
        sizeLabel.setFont(UiTheme.FONT_SMALL);
        sizeLabel.setForeground(own ? new Color(240, 246, 255) : UiTheme.muted());
        card.add(sizeLabel, "growx");
        if (attachment != null) {
            MouseAdapter download = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    actions.download(message, attachment, true);
                }
            };
            installClick(card, download);
        }
        return card;
    }

    private JComponent buildVoice(Attachment attachment) {
        if (attachment == null) return textLabel("[Tin nhắn thoại]", own, 200);
        if (audioFile != null && audioFile.exists()) {
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            wrap.setOpaque(false);
            wrap.add(new VoicePlayerWidget(audioFile, attachment.durationSec, own));
            return wrap;
        }
        JButton download = new JButton("▶  Tải tin nhắn thoại (" + DateTimeUtils.duration(attachment.durationSec) + ")");
        download.setFont(UiTheme.FONT_SMALL);
        download.setForeground(own ? Color.WHITE : UiTheme.accentText());
        download.setBackground(own ? new Color(255, 255, 255, 25) : UiTheme.panel());
        download.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        download.setFocusPainted(false);
        download.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        download.addActionListener(e -> actions.download(message, attachment, false));
        return download;
    }

    private JComponent buildSticker() {
        String sticker = message.content == null ? "" : message.content;
        ImageIcon icon = STICKER_CACHE.computeIfAbsent(sticker, key -> {
            try {
                var stream = getClass().getResourceAsStream("/stickers/" + key + ".png");
                if (stream == null) return null;
                BufferedImage image = javax.imageio.ImageIO.read(stream);
                if (image == null) return null;
                return new ImageIcon(image.getScaledInstance(128, 128, java.awt.Image.SCALE_SMOOTH));
            } catch (Exception e) {
                return null;
            }
        });
        if (icon != null) {
            JLabel label = new JLabel(icon);
            label.setToolTipText("Nhãn dán");
            return label;
        }
        JLabel fallback = new JLabel(sticker);
        fallback.setFont(new Font("SansSerif", Font.PLAIN, 54));
        return fallback;
    }

    private void addFooter() {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        footer.setOpaque(false);
        JLabel time = new JLabel(DateTimeUtils.time(message.createdAt));
        time.setFont(new Font("SansSerif", Font.PLAIN, 10));
        time.setForeground(own ? new Color(240, 246, 255) : UiTheme.muted());
        footer.add(time);
        bubble.add(footer, "growx, alignx right");
    }

    private void buildActionBar() {
        if (!message.recalled) {
            actionBar.add(actionButton("↩", "Trả lời", () -> actions.reply(message)));
            actionBar.add(actionButton("😊", "Cảm xúc", () -> showReactionMenu(actionBar)));
            actionBar.add(actionButton("➦", "Chuyển tiếp", () -> actions.forward(message)));
            if (own) actionBar.add(actionButton("↺", "Thu hồi", () -> actions.recall(message)));
        }
        actionBar.add(actionButton("🗑", "Xóa phía tôi", () -> actions.delete(message)));
    }

    private JButton actionButton(String text, String tooltip, Runnable action) {
        JButton button = new JButton(text);
        button.setToolTipText(tooltip);
        button.setFont(new Font("SansSerif", Font.PLAIN, 13));
        button.setForeground(UiTheme.muted());
        button.setBackground(UiTheme.panel());
        button.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
        button.setFocusPainted(false);
        button.setContentAreaFilled(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> action.run());
        return button;
    }

    private void showReactionMenu(Component anchor) {
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(BorderFactory.createLineBorder(UiTheme.border(), 1, true));
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 2, 3));
        row.setBackground(UiTheme.panel());
        for (Map.Entry<String, String> entry : REACTION_EMOJI.entrySet()) {
            JButton button = new JButton(entry.getValue());
            button.setToolTipText(REACTION_NAME.get(entry.getKey()));
            button.setFont(new Font("SansSerif", Font.PLAIN, 21));
            button.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
            button.setContentAreaFilled(false);
            button.setFocusPainted(false);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(e -> {
                popup.setVisible(false);
                actions.react(message, entry.getKey());
            });
            row.add(button);
        }
        popup.add(row);
        popup.show(anchor, Math.max(0, anchor.getWidth() - 220), -44);
    }

    private void buildReactions() {
        if (message.reactions == null || message.reactions.isEmpty()) return;
        JPanel row = new JPanel(new FlowLayout(own ? FlowLayout.RIGHT : FlowLayout.LEFT, 3, 1));
        row.setOpaque(false);
        row.setAlignmentX(own ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
        for (Map.Entry<String, List<Long>> entry : message.reactions.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            String emoji = REACTION_EMOJI.getOrDefault(entry.getKey(), "👍");
            JButton pill = new JButton(emoji + " " + entry.getValue().size());
            boolean mine = currentUser != null && entry.getValue().contains(currentUser.id);
            pill.setFont(UiTheme.FONT_SMALL);
            pill.setForeground(mine ? UiTheme.accentText() : UiTheme.muted());
            pill.setBackground(mine ? UiTheme.selected() : UiTheme.panel());
            pill.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(mine ? UiTheme.ACCENT : UiTheme.border(), 1, true),
                    BorderFactory.createEmptyBorder(1, 7, 1, 7)));
            pill.setFocusPainted(false);
            pill.setContentAreaFilled(false);
            pill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            pill.setToolTipText(REACTION_NAME.getOrDefault(entry.getKey(), "Cảm xúc"));
            pill.addActionListener(e -> actions.react(message, entry.getKey()));
            row.add(pill);
        }
        container.add(row);
    }

    private void buildReceipts() {
        if (!own || message.recalled) return;
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.RIGHT_ALIGNMENT);
        List<User> readers = message.readBy;
        if (readers != null) {
            int count = 0;
            for (User reader : readers) {
                if (count++ >= 3) break;
                JLabel avatar = new JLabel(AvatarUtil.avatar(reader, 14));
                avatar.setToolTipText(reader.displayName + " đã xem");
                row.add(avatar);
            }
        }
        String status;
        if (readers != null && !readers.isEmpty()) status = "Đã xem";
        else if (message.delivered) status = "Đã nhận";
        else status = "Đã gửi";
        JLabel label = new JLabel(status + "  " + DateTimeUtils.time(message.createdAt));
        label.setFont(new Font("SansSerif", Font.PLAIN, 10));
        label.setForeground(UiTheme.muted());
        row.add(label);
        container.add(row);
    }

    private void installHover(Component component) {
        component.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                actionBar.setVisible(true);
                revalidate();
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!containsMouse(ChatBubblePanel.this)) {
                    actionBar.setVisible(false);
                    revalidate();
                    repaint();
                }
            }
        });
    }

    private boolean containsMouse(Component component) {
        if (!component.isShowing()) return false;
        java.awt.Point point = java.awt.MouseInfo.getPointerInfo().getLocation();
        javax.swing.SwingUtilities.convertPointFromScreen(point, component);
        return component.contains(point);
    }

    private void installClick(Component component, MouseAdapter listener) {
        component.addMouseListener(listener);
        if (component instanceof JComponent jComponent) {
            for (Component child : jComponent.getComponents()) installClick(child, listener);
        }
    }

    private String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    private class BubblePanel extends JPanel {
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (own) {
                    g.setPaint(new GradientPaint(0, 0, UiTheme.bubbleSelfStart(),
                            getWidth(), getHeight(), UiTheme.bubbleSelfEnd()));
                } else {
                    g.setColor(UiTheme.bubbleOther());
                }
                g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 18, 18));
            } finally {
                g.dispose();
            }
            super.paintComponent(graphics);
        }
    }
}
