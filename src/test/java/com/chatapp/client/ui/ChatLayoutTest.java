package com.chatapp.client.ui;

import com.chatapp.client.state.ClientSession;
import com.chatapp.client.ui.components.ChatBubblePanel;
import com.chatapp.client.ui.components.ConversationItemPanel;
import com.chatapp.client.ui.components.VoicePlayerWidget;
import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.BoxLayout;
import java.awt.Dimension;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatLayoutTest {
    @Test
    void themeRefreshPreservesInputAndUpdatesColors() throws Exception {
        boolean original = java.util.prefs.Preferences.userNodeForPackage(UiTheme.class)
                .getBoolean("dark", false);
        try {
            SwingUtilities.invokeAndWait(() -> {
                UiTheme.apply(false);
                assertTrue(contrast(UiTheme.text(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.muted(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.accentText(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.successText(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.errorText(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(java.awt.Color.WHITE, UiTheme.ACCENT) >= 4.5);
                JPanel panel = new JPanel();
                panel.setBackground(UiTheme.panel());
                JTextField field = new JTextField("Tin nhắn đang nhập");
                UiTheme.styleTextInput(field);
                panel.add(field);
                UiTheme.apply(true);
                assertTrue(contrast(UiTheme.text(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.muted(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.accentText(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.successText(), UiTheme.panel()) >= 4.5);
                assertTrue(contrast(UiTheme.errorText(), UiTheme.panel()) >= 4.5);
                UiTheme.refreshTree(panel, false);
                assertEquals(UiTheme.panel(), panel.getBackground());
                assertEquals(UiTheme.input(), field.getBackground());
                assertEquals(UiTheme.text(), field.getForeground());
                assertEquals("Tin nhắn đang nhập", field.getText());
                UiTheme.apply(false);
                UiTheme.refreshTree(panel, true);
                assertEquals(UiTheme.panel(), panel.getBackground());
                assertEquals(UiTheme.input(), field.getBackground());
                assertEquals("Tin nhắn đang nhập", field.getText());
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> UiTheme.apply(original));
        }
    }

    @Test
    void conversationRowKeepsItsHeight() throws Exception {
        AtomicReference<Dimension> maximum = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> maximum.set(new ConversationItemPanel(
                new Conversation(), new ClientSession(), ignored -> {}).getMaximumSize()));
        assertTrue(maximum.get().height <= 80);
    }

    @Test
    void shortBubbleIsNarrowerThanLongBubble() throws Exception {
        AtomicReference<Dimension> shortSize = new AtomicReference<>();
        AtomicReference<Dimension> longSize = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            User user = new User(1, "user", "Người dùng");
            Message shortMessage = new Message();
            shortMessage.content = "Chào!";
            Message longMessage = new Message();
            longMessage.content = "Một tin nhắn dài bằng tiếng Việt để kiểm tra độ rộng bong bóng khi nội dung có nhiều chữ và cần tự xuống dòng.";
            ChatBubblePanel.Actions actions = new ChatBubblePanel.Actions() {
                public void reply(Message m) {}
                public void react(Message m, String r) {}
                public void recall(Message m) {}
                public void delete(Message m) {}
                public void forward(Message m) {}
                public void download(Message m, com.chatapp.common.model.Attachment a, boolean save) {}
                public void openImage(Message m, com.chatapp.common.model.Attachment a, java.io.File f) {}
            };
            shortSize.set(new ChatBubblePanel(shortMessage, true, false, user, user, null, null, actions).getPreferredSize());
            ChatBubblePanel longPanel = new ChatBubblePanel(longMessage, true, false, user, user, null, null, actions);
            longSize.set(longPanel.getPreferredSize());
        });
        assertTrue(shortSize.get().width + 80 < longSize.get().width,
                () -> "short=" + shortSize.get() + ", long=" + longSize.get());
        assertTrue(longSize.get().width < 490, () -> "long=" + longSize.get());
    }

    @Test
    void veryLongUnicodeMessageWrapsWithinBubbleLimit() throws Exception {
        AtomicReference<Dimension> size = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            Message message = new Message();
            message.content = "Tiếng Việt 😀 ".repeat(120);
            User user = new User(1, "user", "Người dùng");
            ChatBubblePanel.Actions actions = new ChatBubblePanel.Actions() {
                public void reply(Message m) {}
                public void react(Message m, String r) {}
                public void recall(Message m) {}
                public void delete(Message m) {}
                public void forward(Message m) {}
                public void download(Message m, com.chatapp.common.model.Attachment a, boolean save) {}
                public void openImage(Message m, com.chatapp.common.model.Attachment a, java.io.File f) {}
            };
            size.set(new ChatBubblePanel(message, false, false, user, user, null, null, actions).getPreferredSize());
        });
        assertTrue(size.get().width < 490, () -> "size=" + size.get());
        assertTrue(size.get().height > 100, () -> "size=" + size.get());
    }

    @Test
    void messageRowsStayTogetherInTallTimeline() throws Exception {
        AtomicReference<Integer> gap = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JPanel timeline = new JPanel();
            timeline.setLayout(new BoxLayout(timeline, BoxLayout.Y_AXIS));
            User user = new User(1, "user", "Người dùng");
            ChatBubblePanel.Actions actions = new ChatBubblePanel.Actions() {
                public void reply(Message m) {}
                public void react(Message m, String r) {}
                public void recall(Message m) {}
                public void delete(Message m) {}
                public void forward(Message m) {}
                public void download(Message m, com.chatapp.common.model.Attachment a, boolean save) {}
                public void openImage(Message m, com.chatapp.common.model.Attachment a, java.io.File f) {}
            };
            Message first = new Message();
            first.content = "Chào bạn";
            Message second = new Message();
            second.content = "Xin chào";
            ChatBubblePanel one = new ChatBubblePanel(first, false, false, user, user, null, null, actions);
            ChatBubblePanel two = new ChatBubblePanel(second, true, false, user, user, null, null, actions);
            timeline.add(one);
            timeline.add(two);
            timeline.setSize(600, 600);
            timeline.doLayout();
            gap.set(two.getY() - (one.getY() + one.getHeight()));
        });
        assertTrue(gap.get() <= 20, () -> "row gap=" + gap.get());
    }

    @Test
    void outgoingVoiceControlsContrastWithBlueBubble() throws Exception {
        AtomicReference<java.awt.Color> play = new AtomicReference<>();
        AtomicReference<java.awt.Color> duration = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            VoicePlayerWidget widget = new VoicePlayerWidget(new java.io.File("unused.wav"), 12, true);
            play.set(((JButton) widget.getComponent(0)).getForeground());
            duration.set(((JLabel) widget.getComponent(2)).getForeground());
        });
        assertEquals(java.awt.Color.WHITE, play.get());
        assertEquals(java.awt.Color.WHITE, duration.get());
    }

    private static double contrast(java.awt.Color a, java.awt.Color b) {
        double light = Math.max(luminance(a), luminance(b));
        double dark = Math.min(luminance(a), luminance(b));
        return (light + 0.05) / (dark + 0.05);
    }

    private static double luminance(java.awt.Color color) {
        double[] values = {color.getRed() / 255.0, color.getGreen() / 255.0, color.getBlue() / 255.0};
        for (int i = 0; i < values.length; i++) {
            values[i] = values[i] <= 0.04045 ? values[i] / 12.92
                    : Math.pow((values[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * values[0] + 0.7152 * values[1] + 0.0722 * values[2];
    }
}
