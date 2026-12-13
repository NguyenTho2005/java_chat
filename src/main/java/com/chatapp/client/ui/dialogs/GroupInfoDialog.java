package com.chatapp.client.ui.dialogs;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.components.AvatarUtil;
import com.chatapp.client.ui.components.RoundedPanel;
import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.User;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

public class GroupInfoDialog extends JDialog {
    public interface Actions {
        void rename(String name);

        void addMembers(List<Long> memberIds);

        void kick(long userId);

        void leave();
    }

    private final Actions actions;
    private final User currentUser;
    private final List<User> friends;
    private Conversation conversation;
    private final JLabel avatarLabel = new JLabel();
    private final JLabel nameLabel = new JLabel();
    private final JLabel countLabel = new JLabel();
    private final JPanel membersPanel = new JPanel();
    private final JPanel adminActions = new JPanel(new MigLayout("insets 0, fillx", "[grow]6[]6[]", "[]"));

    public GroupInfoDialog(Window owner, Conversation conversation, User currentUser,
                           List<User> friends, Actions actions) {
        super(owner, "Thông tin nhóm", ModalityType.MODELESS);
        this.conversation = conversation;
        this.currentUser = currentUser;
        this.friends = friends;
        this.actions = actions;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(500, 680);
        setMinimumSize(new Dimension(420, 520));
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiTheme.canvas());

        RoundedPanel card = new RoundedPanel(UiTheme.panel());
        card.setBorderColor(UiTheme.border());
        card.setBorder(BorderFactory.createEmptyBorder(22, 22, 18, 22));
        card.setLayout(new BorderLayout());
        add(card, BorderLayout.CENTER);

        JPanel header = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow,fill]", "[]4[]2[]14[]10[]"));
        header.setOpaque(false);
        JLabel title = new JLabel("Thông tin nhóm");
        title.setFont(new Font("SansSerif", Font.BOLD, 22));
        title.setForeground(UiTheme.text());
        header.add(title);
        JPanel identity = new JPanel(new MigLayout("insets 6 0 0 0", "[]14[grow]", "[]"));
        identity.setOpaque(false);
        avatarLabel.setPreferredSize(new Dimension(64, 64));
        identity.add(avatarLabel, "w 64!, h 64!");
        JPanel names = new JPanel(new MigLayout("insets 0, wrap 1", "[grow]", "[]3[]"));
        names.setOpaque(false);
        nameLabel.setFont(UiTheme.FONT_TITLE.deriveFont(20f));
        nameLabel.setForeground(UiTheme.text());
        names.add(nameLabel);
        countLabel.setFont(UiTheme.FONT_SMALL);
        countLabel.setForeground(UiTheme.muted());
        names.add(countLabel);
        identity.add(names, "growx");
        header.add(identity);
        adminActions.setOpaque(false);
        header.add(adminActions, "growx");
        card.add(header, BorderLayout.NORTH);

        membersPanel.setLayout(new javax.swing.BoxLayout(membersPanel, javax.swing.BoxLayout.Y_AXIS));
        membersPanel.setBackground(UiTheme.panel());
        JScrollPane scroll = new JScrollPane(membersPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        card.add(scroll, BorderLayout.CENTER);

        JButton leave = UiTheme.ghostButton("Rời khỏi nhóm");
        leave.setForeground(UiTheme.errorText());
        leave.addActionListener(e -> {
            int result = JOptionPane.showConfirmDialog(this, "Bạn chắc chắn muốn rời khỏi nhóm này?",
                    "Rời nhóm", JOptionPane.YES_NO_OPTION);
            if (result == JOptionPane.YES_OPTION) {
                actions.leave();
                dispose();
            }
        });
        JPanel bottom = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));
        bottom.setOpaque(false);
        bottom.add(leave);
        card.add(bottom, BorderLayout.SOUTH);

        setConversation(conversation);
    }

    public void setConversation(Conversation conversation) {
        if (conversation == null) {
            dispose();
            return;
        }
        this.conversation = conversation;
        avatarLabel.setIcon(AvatarUtil.avatar(conversation.displayName(), conversation.avatarPath, null, 64));
        nameLabel.setText(conversation.displayName());
        countLabel.setText(conversation.members.size() + " thành viên");
        boolean admin = conversation.adminIds.contains(currentUser.id);
        adminActions.removeAll();
        if (admin) {
            JButton rename = UiTheme.ghostButton("Đổi tên");
            rename.addActionListener(e -> rename());
            JButton add = UiTheme.primaryButton("Thêm thành viên");
            add.addActionListener(e -> addMembers());
            adminActions.add(rename);
            adminActions.add(add);
        }
        adminActions.revalidate();
        adminActions.repaint();
        renderMembers(admin);
    }

    private void renderMembers(boolean admin) {
        membersPanel.removeAll();
        for (User member : conversation.members) {
            JPanel row = new JPanel(new MigLayout("insets 8 6, fillx", "[]12[grow][]", "[]2[]"));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()));
            row.add(new JLabel(AvatarUtil.avatar(member, 40)), "w 40!, h 40!");
            JLabel name = new JLabel(member.id == currentUser.id ? member.displayName + " (Bạn)" : member.displayName);
            name.setFont(UiTheme.FONT_BOLD);
            name.setForeground(UiTheme.text());
            row.add(name, "growx");
            JLabel role = new JLabel(conversation.adminIds.contains(member.id) ? "Quản trị viên" : "Thành viên");
            role.setFont(UiTheme.FONT_SMALL);
            role.setForeground(conversation.adminIds.contains(member.id) ? UiTheme.accentText() : UiTheme.muted());
            row.add(role, "right");
            if (admin && member.id != currentUser.id) {
                JButton kick = new JButton("Xóa");
                kick.setFont(UiTheme.FONT_SMALL);
                kick.setForeground(UiTheme.errorText());
                kick.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
                kick.setContentAreaFilled(false);
                kick.setFocusPainted(false);
                kick.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                kick.addActionListener(e -> {
                    int result = JOptionPane.showConfirmDialog(this,
                            "Xóa " + member.displayName + " khỏi nhóm?", "Xóa thành viên",
                            JOptionPane.YES_NO_OPTION);
                    if (result == JOptionPane.YES_OPTION) actions.kick(member.id);
                });
                row.add(kick, "wrap");
            } else {
                row.add(new JLabel(), "wrap");
            }
            JLabel status = new JLabel(member.isOnline() ? "● Trực tuyến" : "○ Ngoại tuyến");
            status.setFont(UiTheme.FONT_SMALL);
            status.setForeground(member.isOnline() ? UiTheme.successText() : UiTheme.muted());
            row.add(status, "skip 2, growx");
            membersPanel.add(row);
        }
        membersPanel.revalidate();
        membersPanel.repaint();
    }

    private void rename() {
        String name = JOptionPane.showInputDialog(this, "Tên nhóm mới:", conversation.displayName());
        if (name != null && !name.trim().isEmpty()) actions.rename(name.trim());
    }

    private void addMembers() {
        List<User> available = new ArrayList<>();
        for (User friend : friends) {
            if (conversation.members.stream().noneMatch(m -> m.id == friend.id)) available.add(friend);
        }
        if (available.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Tất cả bạn bè đã có trong nhóm.", "Thêm thành viên",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JPanel panel = new JPanel();
        panel.setLayout(new javax.swing.BoxLayout(panel, javax.swing.BoxLayout.Y_AXIS));
        List<JCheckBox> boxes = new ArrayList<>();
        for (User user : available) {
            JCheckBox box = new JCheckBox(user.displayName + "  @" + user.username);
            box.setFont(UiTheme.FONT);
            box.setOpaque(false);
            boxes.add(box);
            panel.add(box);
        }
        JScrollPane scroll = new JScrollPane(panel);
        scroll.setPreferredSize(new Dimension(320, Math.min(320, 44 + available.size() * 28)));
        int result = JOptionPane.showConfirmDialog(this, scroll, "Chọn thành viên cần thêm",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        List<Long> selected = new ArrayList<>();
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i).isSelected()) selected.add(available.get(i).id);
        }
        if (!selected.isEmpty()) actions.addMembers(selected);
    }
}
