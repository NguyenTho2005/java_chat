package com.chatapp.client.ui.dialogs;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.components.AvatarUtil;
import com.chatapp.client.ui.components.RoundedPanel;
import com.chatapp.common.model.User;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.util.List;

public class AddFriendDialog extends JDialog {
    public interface Actions {
        void search(String query);

        void addFriend(User user);

        void respond(long requestId, boolean accept);

        void openChat(User user);
    }

    private final Actions actions;
    private final JTextField searchField = new JTextField();
    private final JPanel resultsPanel = new JPanel();
    private final JLabel hintLabel = new JLabel("Nhập tên hoặc tên đăng nhập để tìm kiếm bạn bè.");
    private final JButton searchButton = UiTheme.primaryButton("Tìm kiếm");

    public AddFriendDialog(Window owner, Actions actions) {
        this(owner, actions, "");
    }

    public AddFriendDialog(Window owner, Actions actions, String initialQuery) {
        super(owner, "Kết bạn", ModalityType.APPLICATION_MODAL);
        this.actions = actions;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(620, 620);
        setMinimumSize(new Dimension(520, 480));
        setLocationRelativeTo(owner);
        getContentPane().setBackground(UiTheme.canvas());
        setLayout(new BorderLayout());

        RoundedPanel card = new RoundedPanel(UiTheme.panel());
        card.setBorderColor(UiTheme.border());
        card.setLayout(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        add(card, BorderLayout.CENTER);

        JPanel header = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow]", "[]4[]14[]"));
        header.setOpaque(false);
        JLabel title = new JLabel("Tìm bạn bè");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(UiTheme.text());
        header.add(title);
        JLabel subtitle = new JLabel("Kết nối với bạn học, đồng nghiệp và người thân.");
        subtitle.setForeground(UiTheme.muted());
        header.add(subtitle);
        JPanel searchRow = new JPanel(new MigLayout("insets 0, fillx", "[grow]8[]", "[]"));
        searchRow.setOpaque(false);
        UiTheme.styleTextInput(searchField);
        searchField.setToolTipText("Tìm theo tên đăng nhập hoặc tên hiển thị");
        searchRow.add(searchField, "growx, h 42!");
        searchButton.addActionListener(e -> search());
        searchRow.add(searchButton, "h 42!");
        header.add(searchRow, "growx");
        card.add(header, BorderLayout.NORTH);

        resultsPanel.setLayout(new javax.swing.BoxLayout(resultsPanel, javax.swing.BoxLayout.Y_AXIS));
        resultsPanel.setBackground(UiTheme.panel());
        hintLabel.setForeground(UiTheme.muted());
        hintLabel.setHorizontalAlignment(SwingConstants.CENTER);
        hintLabel.setBorder(BorderFactory.createEmptyBorder(40, 20, 40, 20));
        resultsPanel.add(hintLabel);
        JScrollPane scroll = new JScrollPane(resultsPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        card.add(scroll, BorderLayout.CENTER);

        searchField.addActionListener(e -> search());
        getRootPane().setDefaultButton(searchButton);
        if (initialQuery != null && !initialQuery.isBlank()) {
            searchField.setText(initialQuery.trim());
            javax.swing.SwingUtilities.invokeLater(this::search);
        }
    }

    /** Runs a new search in an already open dialog (e.g. from the contacts filter). */
    public void searchFor(String query) {
        if (query == null) return;
        searchField.setText(query.trim());
        if (!query.isBlank()) search();
    }

    private void search() {
        String query = searchField.getText().trim();
        if (query.isEmpty()) {
            hintLabel.setText("Nhập tên hoặc tên đăng nhập để tìm kiếm bạn bè.");
            return;
        }
        searchButton.setEnabled(false);
        searchButton.setText("Đang tìm...");
        resultsPanel.removeAll();
        JLabel loading = new JLabel("Đang tìm kiếm...", SwingConstants.CENTER);
        loading.setForeground(UiTheme.muted());
        loading.setBorder(BorderFactory.createEmptyBorder(40, 0, 40, 0));
        resultsPanel.add(loading);
        resultsPanel.revalidate();
        resultsPanel.repaint();
        actions.search(query);
    }

    public void setResults(List<User> users) {
        searchButton.setEnabled(true);
        searchButton.setText("Tìm kiếm");
        resultsPanel.removeAll();
        if (users == null || users.isEmpty()) {
            JLabel empty = new JLabel("Không tìm thấy người dùng phù hợp", SwingConstants.CENTER);
            empty.setForeground(UiTheme.muted());
            empty.setBorder(BorderFactory.createEmptyBorder(40, 0, 40, 0));
            resultsPanel.add(empty);
        } else {
            for (User user : users) resultsPanel.add(resultRow(user));
        }
        resultsPanel.revalidate();
        resultsPanel.repaint();
    }

    private JPanel resultRow(User user) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(10, 8, 10, 8)));
        row.add(new JLabel(AvatarUtil.avatar(user, 44)), BorderLayout.WEST);

        JPanel text = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow]", "[]2[]"));
        text.setOpaque(false);
        JLabel name = new JLabel(user.displayName);
        name.setFont(UiTheme.FONT_BOLD);
        name.setForeground(UiTheme.text());
        text.add(name, "growx");
        JPanel meta = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        meta.setOpaque(false);
        JLabel username = new JLabel("@" + user.username);
        username.setFont(UiTheme.FONT_SMALL);
        username.setForeground(UiTheme.muted());
        username.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        meta.add(username);
        JLabel status = new JLabel(user.isOnline() ? "● Trực tuyến" : "○ Ngoại tuyến");
        status.setFont(UiTheme.FONT_SMALL);
        status.setForeground(user.isOnline() ? UiTheme.successText() : UiTheme.muted());
        meta.add(status);
        text.add(meta, "growx");
        row.add(text, BorderLayout.CENTER);

        String relation = user.relationStatus == null ? "NONE" : user.relationStatus;
        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        actionPanel.setOpaque(false);
        switch (relation) {
            case "FRIENDS" -> {
                JButton chat = UiTheme.ghostButton("Nhắn tin");
                chat.addActionListener(e -> {
                    dispose();
                    actions.openChat(user);
                });
                actionPanel.add(chat);
            }
            case "OUTGOING" -> {
                JButton pending = UiTheme.ghostButton("Đã gửi lời mời");
                pending.setEnabled(false);
                actionPanel.add(pending);
            }
            case "INCOMING" -> {
                JButton accept = UiTheme.primaryButton("Chấp nhận");
                accept.addActionListener(e -> {
                    actions.respond(user.pendingRequestId, true);
                    accept.setEnabled(false);
                    accept.setText("Đã chấp nhận");
                });
                JButton decline = UiTheme.ghostButton("Từ chối");
                decline.addActionListener(e -> {
                    actions.respond(user.pendingRequestId, false);
                    decline.setEnabled(false);
                    decline.setText("Đã từ chối");
                });
                actionPanel.add(accept);
                actionPanel.add(decline);
            }
            default -> {
                JButton add = UiTheme.primaryButton("Kết bạn");
                add.addActionListener(e -> {
                    actions.addFriend(user);
                    add.setEnabled(false);
                    add.setText("Đã gửi");
                });
                actionPanel.add(add);
            }
        }
        row.add(actionPanel, BorderLayout.EAST);
        return row;
    }
}
