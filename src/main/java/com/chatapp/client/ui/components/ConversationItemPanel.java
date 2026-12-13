package com.chatapp.client.ui.components;

import com.chatapp.client.state.ClientSession;
import com.chatapp.client.ui.UiTheme;
import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.Message;
import com.chatapp.common.util.DateTimeUtils;
import net.miginfocom.swing.MigLayout;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

public class ConversationItemPanel extends JPanel {
    private final ClientSession session;
    private final Consumer<Conversation> onOpen;
    private Conversation conversation;
    private boolean selected;
    private boolean hover;
    private final JLabel nameLabel = new JLabel();
    private final JLabel timeLabel = new JLabel();
    private final JLabel previewLabel = new JLabel();
    private final BadgeLabel unreadLabel = new BadgeLabel();
    private final AvatarPanel avatarPanel;

    public ConversationItemPanel(Conversation conversation, ClientSession session, Consumer<Conversation> onOpen) {
        this.conversation = conversation;
        this.session = session;
        this.onOpen = onOpen;
        setOpaque(false);
        setLayout(new MigLayout("insets 9 10 9 10, fillx", "[]12[grow][]", "[]2[]"));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(280, 76));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        avatarPanel = new AvatarPanel();
        add(avatarPanel, "span 1 2, w 50!, h 50!");
        nameLabel.setFont(UiTheme.FONT_BOLD);
        nameLabel.setForeground(UiTheme.text());
        add(nameLabel, "growx");
        timeLabel.setFont(UiTheme.FONT_SMALL);
        timeLabel.setForeground(UiTheme.muted());
        timeLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        add(timeLabel, "right");
        previewLabel.setFont(UiTheme.FONT_SMALL);
        previewLabel.setForeground(UiTheme.muted());
        add(previewLabel, "growx, wmin 0");
        add(unreadLabel, "right");
        MouseAdapter rowListener = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                onOpen.accept(ConversationItemPanel.this.conversation);
            }
        };
        addMouseListener(rowListener);
        for (java.awt.Component child : getComponents()) child.addMouseListener(rowListener);
        refresh(conversation);
    }

    public void refresh(Conversation conversation) {
        this.conversation = conversation;
        nameLabel.setText(truncate(conversation.displayName(), 26));
        avatarPanel.refresh(conversation);
        Message last = conversation.lastMessage;
        if (last == null) {
            previewLabel.setText(conversation.isGroup() ? "Nhóm mới được tạo" : "Bắt đầu trò chuyện");
            timeLabel.setText("");
        } else {
            String prefix = "";
            if (session.getCurrentUser() != null && last.senderId == session.getCurrentUser().id) {
                prefix = "Bạn: ";
            } else if (conversation.isGroup() && last.senderName != null) {
                prefix = last.senderName + ": ";
            }
            previewLabel.setText(truncate(prefix + preview(last), 34));
            timeLabel.setText(DateTimeUtils.relative(last.createdAt));
        }
        unreadLabel.setCount(conversation.unreadCount);
        setToolTipText(conversation.displayName() + " • " + conversation.statusText());
        repaint();
    }

    private String preview(Message message) {
        if (message.recalled) return "Tin nhắn đã được thu hồi";
        return switch (message.msgType) {
            case "IMAGE" -> "[Hình ảnh]";
            case "FILE" -> "[Tệp tin]";
            case "VOICE" -> "[Tin nhắn thoại]";
            case "STICKER" -> "[Nhãn dán]";
            case "SYSTEM" -> message.content;
            default -> message.content == null ? "" : message.content.replace('\n', ' ');
        };
    }

    private String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (selected || hover) {
                g.setColor(selected ? UiTheme.selected() : UiTheme.hover());
                g.fill(new RoundRectangle2D.Float(4, 2, getWidth() - 8, getHeight() - 4, 16, 16));
            }
        } finally {
            g.dispose();
        }
        super.paintComponent(graphics);
    }

    private class AvatarPanel extends JPanel {
        private Conversation value;

        AvatarPanel() {
            setOpaque(false);
        }

        void refresh(Conversation conversation) {
            value = conversation;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (value == null) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                String avatar = value.isGroup() ? value.avatarPath : value.otherAvatar;
                String data = value.isGroup() ? null : value.otherAvatarData;
                var icon = AvatarUtil.avatar(value.displayName(), avatar, data, 48);
                g.drawImage(icon.getImage(), 1, 1, null);
                if (!value.isGroup()) {
                    boolean online = "ONLINE".equals(value.otherStatus);
                    g.setColor(UiTheme.sidebar());
                    g.fillOval(35, 35, 15, 15);
                    g.setColor(online ? UiTheme.GREEN : new Color(0xA0A4AA));
                    g.fillOval(37, 37, 11, 11);
                } else {
                    g.setColor(UiTheme.panel());
                    g.fillOval(31, 31, 19, 19);
                    g.setColor(UiTheme.ACCENT);
                    g.fillOval(33, 33, 15, 15);
                    g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(1.6f));
                    g.drawLine(37, 40, 40, 43);
                    g.drawLine(40, 43, 44, 37);
                }
            } finally {
                g.dispose();
            }
        }
    }

    private static class BadgeLabel extends JLabel {
        private int count;

        BadgeLabel() {
            setOpaque(false);
            setHorizontalAlignment(CENTER);
            setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 10));
            setForeground(Color.WHITE);
            setPreferredSize(new Dimension(22, 20));
        }

        void setCount(int count) {
            this.count = count;
            setText(count > 0 ? (count > 99 ? "99+" : String.valueOf(count)) : "");
            setPreferredSize(new Dimension(count > 99 ? 34 : 22, 20));
            setVisible(count > 0);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (count <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(UiTheme.ACCENT);
                g.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 14, 14);
            } finally {
                g.dispose();
            }
            super.paintComponent(graphics);
        }
    }
}
