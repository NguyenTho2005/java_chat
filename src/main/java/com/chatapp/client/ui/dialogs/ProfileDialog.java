package com.chatapp.client.ui.dialogs;

import com.chatapp.client.network.TcpClient;
import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.components.AvatarUtil;
import com.chatapp.client.ui.components.RoundedPanel;
import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Window;
import java.io.File;

public class ProfileDialog extends JDialog {
    private final TcpClient client;
    private final JLabel avatarLabel = new JLabel();
    private final JTextField displayNameField = new JTextField();
    private final JTextArea bioArea = new JTextArea(3, 24);
    private final JComboBox<String> statusBox = new JComboBox<>(new String[]{"Trực tuyến", "Đang bận"});
    private final JLabel messageLabel = new JLabel(" ");
    private final JButton saveButton = UiTheme.primaryButton("Lưu thay đổi");
    private final JButton uploadButton = UiTheme.ghostButton("Đổi ảnh đại diện");
    private User user;

    public ProfileDialog(Window owner, User user, TcpClient client) {
        super(owner, "Hồ sơ của tôi", ModalityType.MODELESS);
        this.user = user;
        this.client = client;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(520, 610);
        setMinimumSize(new Dimension(460, 540));
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiTheme.canvas());

        RoundedPanel card = new RoundedPanel(UiTheme.panel());
        card.setBorderColor(UiTheme.border());
        card.setBorder(BorderFactory.createEmptyBorder(24, 26, 22, 26));
        card.setLayout(new MigLayout("insets 0, fillx, wrap 1", "[grow,fill]", "[]16[]10[]8[]10[]8[]10[]12[]8[]"));
        add(card, BorderLayout.CENTER);

        JLabel title = new JLabel("Hồ sơ cá nhân");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(UiTheme.text());
        card.add(title);

        JPanel avatarRow = new JPanel(new MigLayout("insets 0, fillx", "[]16[grow]", "[]"));
        avatarRow.setOpaque(false);
        avatarLabel.setPreferredSize(new Dimension(84, 84));
        avatarRow.add(avatarLabel, "w 84!, h 84!");
        JPanel avatarInfo = new JPanel(new MigLayout("insets 0, wrap 1", "[grow]", "[]4[]8[]"));
        avatarInfo.setOpaque(false);
        JLabel username = new JLabel("@" + user.username);
        username.setFont(UiTheme.FONT_BOLD);
        username.setForeground(UiTheme.muted());
        avatarInfo.add(username);
        JLabel hint = new JLabel("Ảnh JPG/PNG, tối đa 2 MB");
        hint.setFont(UiTheme.FONT_SMALL);
        hint.setForeground(UiTheme.muted());
        avatarInfo.add(hint);
        uploadButton.addActionListener(e -> chooseAvatar());
        avatarInfo.add(uploadButton);
        avatarRow.add(avatarInfo, "growx");
        card.add(avatarRow);

        card.add(fieldLabel("Tên hiển thị"));
        UiTheme.styleTextInput(displayNameField);
        card.add(displayNameField, "h 42!");
        card.add(fieldLabel("Tiểu sử"));
        bioArea.setLineWrap(true);
        bioArea.setWrapStyleWord(true);
        bioArea.setFont(UiTheme.FONT);
        bioArea.setBackground(UiTheme.input());
        bioArea.setForeground(UiTheme.text());
        bioArea.setBorder(BorderFactory.createEmptyBorder(9, 11, 9, 11));
        JScrollPane bioScroll = new JScrollPane(bioArea);
        bioScroll.setBorder(BorderFactory.createLineBorder(UiTheme.border(), 1, true));
        card.add(bioScroll, "h 92!");
        card.add(fieldLabel("Trạng thái"));
        statusBox.setFont(UiTheme.FONT);
        statusBox.setBackground(UiTheme.input());
        statusBox.setForeground(UiTheme.text());
        card.add(statusBox, "h 38!, w 180!");

        messageLabel.setFont(UiTheme.FONT_SMALL);
        messageLabel.setForeground(UiTheme.muted());
        card.add(messageLabel, "growx");

        JPanel actions = new JPanel(new MigLayout("insets 0, fillx", "[grow][]8[]", "[]"));
        actions.setOpaque(false);
        JButton cancel = UiTheme.ghostButton("Đóng");
        cancel.addActionListener(e -> dispose());
        actions.add(cancel, "right");
        saveButton.addActionListener(e -> save());
        actions.add(saveButton);
        card.add(actions, "growx");

        setUser(user);
    }

    private JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UiTheme.FONT_BOLD);
        label.setForeground(UiTheme.text());
        return label;
    }

    public void setUser(User user) {
        if (user == null) return;
        this.user = user;
        displayNameField.setText(user.displayName == null ? "" : user.displayName);
        bioArea.setText(user.bio == null ? "" : user.bio);
        statusBox.setSelectedIndex("BUSY".equals(user.status) ? 1 : 0);
        avatarLabel.setIcon(AvatarUtil.avatar(user, 84));
    }

    public void updateAvatar(User user) {
        if (user == null) return;
        this.user.avatarPath = user.avatarPath;
        this.user.avatarData = user.avatarData;
        avatarLabel.setIcon(AvatarUtil.avatar(user, 84));
        messageLabel.setForeground(UiTheme.successText());
        messageLabel.setText("Đã cập nhật ảnh đại diện");
        uploadButton.setEnabled(true);
        uploadButton.setText("Đổi ảnh đại diện");
    }

    private void save() {
        String displayName = displayNameField.getText().trim();
        if (displayName.isEmpty()) {
            messageLabel.setForeground(UiTheme.errorText());
            messageLabel.setText("Tên hiển thị không được để trống");
            return;
        }
        saveButton.setEnabled(false);
        saveButton.setText("Đang lưu...");
        messageLabel.setForeground(UiTheme.muted());
        messageLabel.setText("Đang cập nhật hồ sơ...");
        client.send(Packet.of(PacketType.PROFILE_UPDATE)
                .put("displayName", displayName)
                .put("bio", bioArea.getText().trim())
                .put("status", statusBox.getSelectedIndex() == 1 ? "BUSY" : "ONLINE"));
        javax.swing.Timer timer = new javax.swing.Timer(900, e -> {
            saveButton.setEnabled(true);
            saveButton.setText("Lưu thay đổi");
        });
        timer.setRepeats(false);
        timer.start();
    }

    public void showMessage(String message, boolean success) {
        messageLabel.setForeground(success ? UiTheme.successText() : UiTheme.errorText());
        messageLabel.setText(message);
        saveButton.setEnabled(true);
        saveButton.setText("Lưu thay đổi");
    }

    private void chooseAvatar() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Chọn ảnh đại diện");
        chooser.setFileFilter(new FileNameExtensionFilter("Ảnh (JPG, PNG, GIF, WEBP)", "jpg", "jpeg", "png", "gif", "webp"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file.length() > 2L * 1024 * 1024) {
            messageLabel.setForeground(UiTheme.errorText());
            messageLabel.setText("Ảnh đại diện tối đa 2 MB");
            return;
        }
        uploadButton.setEnabled(false);
        uploadButton.setText("Đang tải ảnh...");
        messageLabel.setForeground(UiTheme.muted());
        messageLabel.setText("Đang tải ảnh lên máy chủ...");
        client.uploadFile(file, "AVATAR", 0, "FILE", null, 0, "", new TcpClient.UploadCallback() {
            @Override
            public void onProgress(long sent, long total) {
                SwingUtilities.invokeLater(() -> messageLabel.setText("Đang tải ảnh: "
                        + (int) (sent * 100 / Math.max(1, total)) + "%"));
            }

            @Override
            public void onComplete() {
                SwingUtilities.invokeLater(() -> messageLabel.setText("Đang đồng bộ ảnh đại diện..."));
            }

            @Override
            public void onError(String message) {
                SwingUtilities.invokeLater(() -> {
                    uploadButton.setEnabled(true);
                    uploadButton.setText("Đổi ảnh đại diện");
                    messageLabel.setForeground(UiTheme.errorText());
                    messageLabel.setText(message);
                });
            }
        });
    }
}
