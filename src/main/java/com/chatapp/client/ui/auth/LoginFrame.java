package com.chatapp.client.ui.auth;

import com.chatapp.client.network.PacketListener;
import com.chatapp.client.network.TcpClient;
import com.chatapp.client.state.ClientSession;
import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.components.RoundedPanel;
import com.chatapp.client.ui.main.MainChatFrame;
import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.Constants;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

public class LoginFrame extends JFrame implements PacketListener {
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final JTextField hostField = new JTextField("localhost");
    private final JTextField portField = new JTextField(String.valueOf(Constants.DEFAULT_PORT));
    private final JTextField usernameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton loginButton = UiTheme.primaryButton("Đăng nhập");
    private final JButton themeButton = new JButton(UiTheme.isDark() ? "Chế độ sáng" : "Chế độ tối");
    private RegisterPanel registerPanel;
    private TcpClient client = new TcpClient();
    private boolean busy;

    public LoginFrame() {
        super(Constants.APP_NAME + " • Đăng nhập");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(940, 600));
        setSize(1040, 660);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiTheme.canvas());

        registerPanel = new RegisterPanel((username, displayName, password) -> {
            if (busy) return;
            if (!ensureConnection()) return;
            busy = true;
            registerPanel.setBusy(true);
            client.send(Packet.of(PacketType.REGISTER)
                    .put("username", username)
                    .put("displayName", displayName)
                    .put("password", password));
        });

        add(buildBrandPanel(), BorderLayout.WEST);
        add(buildFormArea(), BorderLayout.CENTER);
        getRootPane().setDefaultButton(loginButton);
    }

    private JPanel buildBrandPanel() {
        JPanel brand = new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    LinearGradientPaint gradient = new LinearGradientPaint(0, 0, getWidth(), getHeight(),
                            new float[]{0f, 0.55f, 1f},
                            new Color[]{new Color(0x0047C7), new Color(0x0068FF), new Color(0x36A3FF)});
                    g.setPaint(gradient);
                    g.fillRect(0, 0, getWidth(), getHeight());
                    g.setColor(new Color(255, 255, 255, 22));
                    g.fillOval(-120, -100, 360, 360);
                    g.fillOval(getWidth() - 190, getHeight() - 220, 380, 380);
                    g.setColor(new Color(255, 255, 255, 16));
                    g.setStroke(new BasicStroke(2));
                    for (int i = 0; i < 5; i++) {
                        g.drawOval(40 + i * 36, getHeight() - 240 - i * 16, 230, 230);
                    }
                } finally {
                    g.dispose();
                }
            }
        };
        brand.setOpaque(true);
        brand.setPreferredSize(new Dimension(430, 0));
        brand.setLayout(new MigLayout("insets 46 40 42 40, fillx, wrap 1", "[grow]", "[]24[]20[]10[]16[]14[]14[]14[]push[]"));
        JLabel logo = new JLabel("Z");
        logo.setOpaque(true);
        logo.setBackground(Color.WHITE);
        logo.setForeground(UiTheme.accentText());
        logo.setFont(new Font("SansSerif", Font.BOLD, 36));
        logo.setHorizontalAlignment(JLabel.CENTER);
        logo.setPreferredSize(new Dimension(62, 62));
        logo.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
        brand.add(logo, "w 62!, h 62!");
        JLabel title = new JLabel("ZaloChat");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 38));
        brand.add(title);
        JLabel subtitle = new JLabel("Trò chuyện gần nhau hơn.");
        subtitle.setForeground(new Color(255, 255, 255, 215));
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 17));
        brand.add(subtitle, "gapbottom 26");
        brand.add(feature("💬", "Nhắn tin thời gian thực", "Kết nối TCP riêng, an toàn và tức thì"), "growx");
        brand.add(feature("📞", "Tin nhắn thoại & tệp", "Chia sẻ ảnh, tài liệu và ghi âm"), "growx");
        brand.add(feature("👥", "Nhóm chat tiện lợi", "Quản lý thành viên như Zalo"), "growx");
        JLabel footer = new JLabel("Đồ án Lập trình mạng • Java TCP Socket");
        footer.setForeground(new Color(255, 255, 255, 160));
        footer.setFont(UiTheme.FONT_SMALL);
        brand.add(footer, "growx");
        return brand;
    }

    private JPanel feature(String icon, String title, String description) {
        JPanel panel = new JPanel(new MigLayout("insets 8 0, fillx", "[]14[grow]", "[]2[]"));
        panel.setOpaque(false);
        JLabel iconLabel = new JLabel(icon);
        iconLabel.setFont(new Font("SansSerif", Font.PLAIN, 23));
        panel.add(iconLabel, "span 1 2, top");
        JLabel titleLabel = new JLabel(title);
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(UiTheme.FONT_BOLD);
        panel.add(titleLabel, "growx, wrap");
        JLabel descriptionLabel = new JLabel(description);
        descriptionLabel.setForeground(new Color(255, 255, 255, 185));
        descriptionLabel.setFont(UiTheme.FONT_SMALL);
        panel.add(descriptionLabel, "growx");
        return panel;
    }

    private JPanel buildFormArea() {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(true);
        wrapper.setBackground(UiTheme.canvas());
        wrapper.setBorder(BorderFactory.createEmptyBorder(24, 36, 24, 36));

        RoundedPanel card = new RoundedPanel(UiTheme.panel());
        card.setBorderColor(UiTheme.border());
        card.setRadius(24);
        card.setLayout(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(18, 28, 24, 28));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JPanel serverFields = new JPanel(new MigLayout("insets 0", "[]8[]4[]4[]", "[]"));
        serverFields.setOpaque(false);
        JLabel serverLabel = new JLabel("Máy chủ TCP");
        serverLabel.setFont(UiTheme.FONT_BOLD);
        serverLabel.setForeground(UiTheme.muted());
        serverFields.add(serverLabel);
        hostField.setPreferredSize(new Dimension(130, 34));
        portField.setPreferredSize(new Dimension(64, 34));
        UiTheme.styleTextInput(hostField);
        UiTheme.styleTextInput(portField);
        hostField.setToolTipText("Địa chỉ IP hoặc hostname của máy chủ");
        portField.setToolTipText("Cổng máy chủ (mặc định 8888)");
        serverFields.add(hostField, "w 130!, h 34!");
        JLabel colon = new JLabel(":");
        colon.setForeground(UiTheme.muted());
        serverFields.add(colon);
        serverFields.add(portField, "w 64!, h 34!");
        top.add(serverFields, BorderLayout.WEST);
        UiTheme.styleGhost(themeButton);
        themeButton.setToolTipText("Chuyển giao diện sáng/tối");
        themeButton.addActionListener(e -> {
            UiTheme.toggle(this);
            themeButton.setText(UiTheme.isDark() ? "Chế độ sáng" : "Chế độ tối");
        });
        top.add(themeButton, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        cardPanel.setOpaque(false);
        cardPanel.add(buildLoginPanel(), "login");
        cardPanel.add(registerPanel, "register");
        card.add(cardPanel, BorderLayout.CENTER);
        cards.show(cardPanel, "login");

        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.weighty = 1;
        constraints.fill = GridBagConstraints.BOTH;
        wrapper.add(card, constraints);
        return wrapper;
    }

    private JPanel buildLoginPanel() {
        JPanel panel = new JPanel(new MigLayout("insets 30 4 4 4, fillx, wrap 1", "[grow,fill]", "[]10[]8[]8[]8[]8[]12[]10[]"));
        panel.setOpaque(false);
        JLabel title = new JLabel("Chào mừng trở lại 👋");
        title.setFont(new Font("SansSerif", Font.BOLD, 29));
        title.setForeground(UiTheme.text());
        panel.add(title);
        JLabel subtitle = new JLabel("Đăng nhập để tiếp tục những cuộc trò chuyện của bạn.");
        subtitle.setForeground(UiTheme.muted());
        subtitle.setFont(UiTheme.FONT);
        panel.add(subtitle, "gapbottom 16");

        panel.add(formLabel("Tên đăng nhập"));
        UiTheme.styleTextInput(usernameField);
        panel.add(usernameField, "h 44!");
        panel.add(formLabel("Mật khẩu"));
        UiTheme.styleTextInput(passwordField);
        panel.add(passwordField, "h 44!");

        statusLabel.setFont(UiTheme.FONT_SMALL);
        statusLabel.setForeground(UiTheme.errorText());
        panel.add(statusLabel, "growx");

        loginButton.addActionListener(e -> login());
        passwordField.addActionListener(e -> login());
        panel.add(loginButton, "growx, h 46!, gaptop 4");

        JPanel switchRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 4, 0));
        switchRow.setOpaque(false);
        JLabel question = new JLabel("Chưa có tài khoản?");
        question.setForeground(UiTheme.muted());
        JLabel link = linkLabel("Đăng ký ngay");
        link.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                showRegister();
            }
        });
        switchRow.add(question);
        switchRow.add(link);
        panel.add(switchRow, "growx, gaptop 6");
        return panel;
    }

    private JLabel formLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UiTheme.FONT_BOLD);
        label.setForeground(UiTheme.text());
        return label;
    }

    private JLabel linkLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(UiTheme.accentText());
        label.setFont(UiTheme.FONT_BOLD);
        label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return label;
    }

    private void showRegister() {
        statusLabel.setText(" ");
        registerPanel.reset();
        cards.show(cardPanel, "register");
    }

    private void login() {
        if (busy) return;
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        if (username.isBlank() || password.isBlank()) {
            statusLabel.setText("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu");
            return;
        }
        if (!ensureConnection()) return;
        busy = true;
        loginButton.setEnabled(false);
        loginButton.setText("Đang đăng nhập...");
        statusLabel.setForeground(UiTheme.muted());
        statusLabel.setText("Đang xác thực...");
        client.send(Packet.of(PacketType.LOGIN)
                .put("username", username)
                .put("password", password));
    }

    private boolean ensureConnection() {
        if (client.isConnected()) return true;
        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            statusLabel.setForeground(UiTheme.errorText());
            statusLabel.setText("Cổng máy chủ không hợp lệ");
            return false;
        }
        if (host.isBlank()) {
            statusLabel.setForeground(UiTheme.errorText());
            statusLabel.setText("Vui lòng nhập địa chỉ máy chủ");
            return false;
        }
        busy = true;
        loginButton.setEnabled(false);
        loginButton.setText("Đang kết nối...");
        statusLabel.setForeground(UiTheme.muted());
        statusLabel.setText("Đang kết nối tới " + host + ":" + port + "...");
        hostField.setEnabled(false);
        portField.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                client.connect(host, port, LoginFrame.this);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    busy = false;
                    loginButton.setEnabled(true);
                    loginButton.setText("Đăng nhập");
                    statusLabel.setForeground(UiTheme.successText());
                    statusLabel.setText("Đã kết nối máy chủ");
                    login();
                } catch (Exception e) {
                    busy = false;
                    client = new TcpClient();
                    hostField.setEnabled(true);
                    portField.setEnabled(true);
                    loginButton.setEnabled(true);
                    loginButton.setText("Đăng nhập");
                    statusLabel.setForeground(UiTheme.errorText());
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    statusLabel.setText("Không thể kết nối: " + cause.getMessage());
                }
            }
        }.execute();
        return false;
    }

    @Override
    public void onPacket(Packet packet) {
        SwingUtilities.invokeLater(() -> {
            if (packet.getType() == PacketType.LOGIN_RESULT) {
                handleLoginResult(packet);
            } else if (packet.getType() == PacketType.REGISTER_RESULT) {
                busy = false;
                loginButton.setEnabled(true);
                loginButton.setText("Đăng nhập");
                if (packet.getBoolean("success")) {
                    registerPanel.showSuccess(packet.getString("message", "Đăng ký thành công"));
                    String username = packet.getObject("user", User.class) == null ? ""
                            : packet.getObject("user", User.class).username;
                    usernameField.setText(username);
                    javax.swing.Timer timer = new javax.swing.Timer(1100, e -> {
                        cards.show(cardPanel, "login");
                        statusLabel.setForeground(UiTheme.successText());
                        statusLabel.setText("Đăng ký thành công, hãy đăng nhập");
                        passwordField.requestFocusInWindow();
                    });
                    timer.setRepeats(false);
                    timer.start();
                } else {
                    registerPanel.showError(packet.getString("message", "Đăng ký thất bại"));
                }
            } else if (packet.getType() == PacketType.ERROR) {
                busy = false;
                loginButton.setEnabled(true);
                loginButton.setText("Đăng nhập");
                registerPanel.setBusy(false);
                statusLabel.setForeground(UiTheme.errorText());
                statusLabel.setText(packet.getString("message", "Đã xảy ra lỗi"));
                registerPanel.showError(packet.getString("message", "Đã xảy ra lỗi"));
            }
        });
    }

    private void handleLoginResult(Packet packet) {
        if (!packet.getBoolean("success")) {
            busy = false;
            loginButton.setEnabled(true);
            loginButton.setText("Đăng nhập");
            statusLabel.setForeground(UiTheme.errorText());
            statusLabel.setText(packet.getString("message", "Đăng nhập thất bại"));
            return;
        }
        User user = packet.getObject("user", User.class);
        List<User> friends = packet.getList("friends", User.class);
        List<FriendRequest> incoming = packet.getList("incoming", FriendRequest.class);
        List<FriendRequest> outgoing = packet.getList("outgoing", FriendRequest.class);
        List<Conversation> conversations = packet.getList("conversations", Conversation.class);
        ClientSession session = new ClientSession();
        session.setCurrentUser(user);
        session.setInitial(friends, incoming, outgoing, conversations);
        MainChatFrame frame = new MainChatFrame(client, session);
        frame.setVisible(true);
        dispose();
    }

    @Override
    public void onDisconnected(Throwable cause) {
        SwingUtilities.invokeLater(() -> {
            busy = false;
            client = new TcpClient();
            hostField.setEnabled(true);
            portField.setEnabled(true);
            loginButton.setEnabled(true);
            loginButton.setText("Đăng nhập");
            statusLabel.setForeground(UiTheme.errorText());
            statusLabel.setText(cause == null ? "Mất kết nối máy chủ" : cause.getMessage());
        });
    }

    @Override
    public void onDownloadComplete(long attachmentId, String transferId, java.io.File file, boolean saveToDownloads) {
    }
}
