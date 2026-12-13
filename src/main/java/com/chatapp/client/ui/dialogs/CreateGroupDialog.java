package com.chatapp.client.ui.dialogs;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.components.AvatarUtil;
import com.chatapp.client.ui.components.RoundedPanel;
import com.chatapp.common.model.User;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Window;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CreateGroupDialog extends JDialog {
    public interface Listener {
        void createGroup(String name, List<Long> memberIds);
    }

    private final Listener listener;
    private final JTextField nameField = new JTextField();
    private final JTextField filterField = new JTextField();
    private final JPanel membersPanel = new JPanel();
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton createButton = UiTheme.primaryButton("Tạo nhóm");
    private final Map<Long, JCheckBox> checks = new LinkedHashMap<>();
    private final List<User> friends;
    private final JLabel selectedLabel = new JLabel("Đã chọn 0 thành viên");

    public CreateGroupDialog(Window owner, List<User> friends, Listener listener) {
        super(owner, "Tạo nhóm mới", ModalityType.APPLICATION_MODAL);
        this.friends = friends == null ? List.of() : friends;
        this.listener = listener;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(600, 680);
        setMinimumSize(new Dimension(500, 520));
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiTheme.canvas());

        RoundedPanel card = new RoundedPanel(UiTheme.panel());
        card.setBorderColor(UiTheme.border());
        card.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        card.setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);

        JPanel top = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow,fill]", "[]4[]14[]8[]10[]"));
        top.setOpaque(false);
        JLabel title = new JLabel("Tạo nhóm mới");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(UiTheme.text());
        top.add(title);
        JLabel subtitle = new JLabel("Chọn ít nhất 2 người bạn để bắt đầu cuộc trò chuyện nhóm.");
        subtitle.setForeground(UiTheme.muted());
        top.add(subtitle);
        UiTheme.styleTextInput(nameField);
        nameField.putClientProperty("JTextField.placeholderText", "Tên nhóm, ví dụ: Nhóm đồ án LTM");
        top.add(nameField, "growx, h 42!");
        UiTheme.styleTextInput(filterField);
        filterField.putClientProperty("JTextField.placeholderText", "Tìm bạn bè...");
        top.add(filterField, "growx, h 38!");
        card.add(top, BorderLayout.NORTH);

        membersPanel.setLayout(new javax.swing.BoxLayout(membersPanel, javax.swing.BoxLayout.Y_AXIS));
        membersPanel.setBackground(UiTheme.panel());
        JScrollPane scroll = new JScrollPane(membersPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        card.add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new MigLayout("insets 8 0 0 0, fillx", "[grow][]8[]", "[]"));
        bottom.setOpaque(false);
        selectedLabel.setForeground(UiTheme.muted());
        selectedLabel.setFont(UiTheme.FONT_SMALL);
        bottom.add(selectedLabel, "growx");
        errorLabel.setForeground(UiTheme.errorText());
        errorLabel.setFont(UiTheme.FONT_SMALL);
        JButton cancel = UiTheme.ghostButton("Hủy");
        cancel.addActionListener(e -> dispose());
        bottom.add(errorLabel);
        bottom.add(cancel);
        createButton.addActionListener(e -> submit());
        bottom.add(createButton);
        card.add(bottom, BorderLayout.SOUTH);

        filterField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { render(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { render(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { render(); }
        });
        render();
    }

    private void render() {
        membersPanel.removeAll();
        checks.clear();
        String filter = filterField.getText().trim().toLowerCase();
        for (User friend : friends) {
            if (!filter.isEmpty() && !friend.displayName.toLowerCase().contains(filter)
                    && !friend.username.toLowerCase().contains(filter)) continue;
            JCheckBox check = new JCheckBox();
            check.setOpaque(false);
            checks.put(friend.id, check);
            check.addActionListener(e -> updateSelected());
            JPanel row = new JPanel(new MigLayout("insets 8 6, fillx", "[]12[]10[grow]", "[]2[]"));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()));
            row.add(check, "w 22!");
            row.add(new JLabel(AvatarUtil.avatar(friend, 40)), "w 40!, h 40!");
            JLabel name = new JLabel(friend.displayName);
            name.setFont(UiTheme.FONT_BOLD);
            name.setForeground(UiTheme.text());
            row.add(name, "growx");
            JLabel username = new JLabel("@" + friend.username);
            username.setFont(UiTheme.FONT_SMALL);
            username.setForeground(UiTheme.muted());
            row.add(username, "growx, wrap");
            membersPanel.add(row);
        }
        if (checks.isEmpty()) {
            JLabel empty = new JLabel("Chưa có bạn bè phù hợp. Hãy kết bạn trước.", SwingConstants.CENTER);
            empty.setForeground(UiTheme.muted());
            empty.setBorder(BorderFactory.createEmptyBorder(40, 0, 40, 0));
            membersPanel.add(empty);
        }
        updateSelected();
        membersPanel.revalidate();
        membersPanel.repaint();
    }

    private void updateSelected() {
        long count = checks.values().stream().filter(JCheckBox::isSelected).count();
        selectedLabel.setText("Đã chọn " + count + " thành viên");
    }

    private void submit() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            errorLabel.setText("Vui lòng nhập tên nhóm");
            return;
        }
        List<Long> selected = new ArrayList<>();
        checks.forEach((id, check) -> {
            if (check.isSelected()) selected.add(id);
        });
        if (selected.size() < 2) {
            errorLabel.setText("Chọn ít nhất 2 thành viên");
            return;
        }
        errorLabel.setText(" ");
        setBusy(true);
        listener.createGroup(name, selected);
    }

    public void setBusy(boolean busy) {
        createButton.setEnabled(!busy);
        createButton.setText(busy ? "Đang tạo..." : "Tạo nhóm");
    }

    public void showError(String message) {
        errorLabel.setText(message);
        setBusy(false);
    }
}
