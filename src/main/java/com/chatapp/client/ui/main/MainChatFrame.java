package com.chatapp.client.ui.main;

import com.chatapp.client.network.PacketListener;
import com.chatapp.client.network.TcpClient;
import com.chatapp.client.state.ClientSession;
import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.auth.LoginFrame;
import com.chatapp.client.ui.components.AvatarUtil;
import com.chatapp.client.ui.components.ChatBubblePanel;
import com.chatapp.client.ui.components.ConversationItemPanel;
import com.chatapp.client.ui.components.EmojiPickerPopup;
import com.chatapp.client.ui.components.ImageViewerDialog;
import com.chatapp.client.ui.components.RoundedPanel;
import com.chatapp.client.ui.components.UiIcon;
import com.chatapp.client.ui.dialogs.AddFriendDialog;
import com.chatapp.client.ui.dialogs.CreateGroupDialog;
import com.chatapp.client.ui.dialogs.GroupInfoDialog;
import com.chatapp.client.ui.dialogs.ProfileDialog;
import com.chatapp.common.model.Attachment;
import com.chatapp.common.model.Conversation;
import com.chatapp.common.model.FriendRequest;
import com.chatapp.common.model.Message;
import com.chatapp.common.model.User;
import com.chatapp.common.protocol.Packet;
import com.chatapp.common.protocol.PacketType;
import com.chatapp.common.util.AudioRecorderUtil;
import com.chatapp.common.util.Constants;
import com.chatapp.common.util.DateTimeUtils;
import com.chatapp.common.util.FileUtils;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainChatFrame extends JFrame implements PacketListener {
    private final TcpClient client;
    private final ClientSession session;
    private final CardLayout middleCards = new CardLayout();
    private final JPanel middleHost = new JPanel(middleCards);
    private final JPanel conversationList = new JPanel();
    private final JPanel contactsContent = new JPanel();
    private final JPanel activityContent = new JPanel();
    private final JTextField contactSearch = new JTextField();
    private final JPanel settingsContent = new JPanel();
    private final JTextField conversationSearch = new JTextField();
    private final CardLayout chatCards = new CardLayout();
    private final JPanel chatHost = new JPanel(chatCards);
    private final JPanel activeChat = new JPanel(new BorderLayout());
    private final JPanel emptyPanel = new JPanel();
    private final JPanel messagesPanel = new JPanel();
    private final JScrollPane messagesScroll;
    private final JLabel chatAvatar = new JLabel();
    private final JLabel chatName = new JLabel();
    private final JLabel chatStatus = new JLabel();
    private final JPanel infoDrawer = new JPanel(new BorderLayout());
    private final JPanel infoContent = new JPanel();
    private final JTextArea inputArea = new JTextArea(2, 20);
    private JScrollPane inputScroll;
    private final JButton sendButton = UiTheme.primaryButton("Gửi");
    private final JButton micButton = new JButton("🎙");
    private final JLabel uploadStatus = new JLabel(" ");
    private final JLabel recordLabel = new JLabel(" ");
    private final JPanel replyBar = new JPanel(new BorderLayout());
    private final JLabel replyLabel = new JLabel();
    private final JPanel chatSearchBar = new JPanel(new BorderLayout());
    private final JTextField chatSearchField = new JTextField();
    private final JLabel toastLabel = new JLabel(" ");
    private final JLabel connectionLabel = new JLabel();
    private final JPanel navRail = new JPanel();
    private final JPanel messagesCenter = new JPanel(new BorderLayout());
    private final JPanel inputWrapper = new JPanel(new BorderLayout());
    private final JPanel headerPanel = new JPanel(new BorderLayout());
    private final JPanel topNorth = new JPanel();
    private final JPanel statusBar = new JPanel(new BorderLayout());
    private final AvatarHeader avatarHeader = new AvatarHeader();
    private final NavItem messagesNav;
    private final NavItem contactsNav;
    private final NavItem activityNav;
    private final NavItem settingsNav;
    private final NavItem themeNav;
    private final Set<Long> historyLoaded = new HashSet<>();
    private final Set<Long> historyExhausted = new HashSet<>();
    private final Set<Long> requestedDownloads = new HashSet<>();
    private final Set<Long> failedDownloads = new HashSet<>();
    private final Map<Long, Long> lastReadSent = new java.util.HashMap<>();
    private long historyLoadingConversation;
    private Conversation currentConversation;
    private Message replyTo;
    private AddFriendDialog addFriendDialog;
    private CreateGroupDialog createGroupDialog;
    private ProfileDialog profileDialog;
    private GroupInfoDialog groupInfoDialog;
    private AudioRecorderUtil recorder;
    private File recordingFile;
    private Message recordingReply;
    private long recordingConversationId;
    private Timer recordingTimer;
    private Timer typingStopTimer;
    private Timer headerTimer;
    private Timer toastTimer;
    private Timer activityTimer;
    private boolean loggedOut;
    private boolean infoVisible;
    private String currentMiddleCard = "messages";

    public MainChatFrame(TcpClient client, ClientSession session) {
        super(Constants.APP_NAME + " • " + session.getCurrentUser().displayName);
        this.client = client;
        this.session = session;
        client.setListener(this);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(960, 640));
        setSize(1320, 820);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiTheme.canvas());

        messagesScroll = new JScrollPane(messagesPanel);
        messagesScroll.setBorder(BorderFactory.createEmptyBorder());
        messagesScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        messagesScroll.getVerticalScrollBar().setUnitIncrement(18);
        messagesScroll.getViewport().setBackground(UiTheme.canvas());

        messagesNav = new NavItem("messages", "Tin nhắn", () -> showMiddle("messages"));
        contactsNav = new NavItem("contacts", "Danh bạ", () -> showMiddle("contacts"));
        activityNav = new NavItem("activity", "Hoạt động", () -> showMiddle("activity"));
        settingsNav = new NavItem("settings", "Cài đặt", () -> showMiddle("settings"));
        themeNav = new NavItem("theme", "Sáng/Tối", this::toggleTheme);

        buildUI();
        wireEvents();
        refreshAll();
        connectionLabel.setText("● Đã kết nối • " + client.getHost() + ":" + client.getPort());

        headerTimer = new Timer(1000, e -> refreshHeaderStatus());
        headerTimer.start();
        activityTimer = new Timer(12_000, e -> {
            if (!loggedOut && "activity".equals(currentMiddleCard)) requestOnlineUsers();
        });
        activityTimer.start();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmExit();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                stopTimers();
            }
        });
    }

    private void buildUI() {
        add(buildNavRail(), BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(UiTheme.canvas());
        main.add(buildMiddlePanel(), BorderLayout.WEST);
        main.add(buildChatArea(), BorderLayout.CENTER);
        add(main, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);
    }

    private JPanel buildNavRail() {
        navRail.setLayout(new MigLayout("insets 10 6 10 6, fillx, wrap 1, alignx center", "[52!]", "[]10[]10[]10[]8[]8[]push[]8[]"));
        navRail.setBackground(UiTheme.sidebar());
        navRail.setPreferredSize(new Dimension(68, 0));
        navRail.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, UiTheme.border()));
        avatarHeader.setPreferredSize(new Dimension(46, 46));
        avatarHeader.setToolTipText("Hồ sơ của bạn");
        avatarHeader.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        avatarHeader.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                openProfile();
            }
        });
        navRail.add(avatarHeader, "w 46!, h 46!");
        navRail.add(messagesNav, "growx");
        navRail.add(contactsNav, "growx");
        navRail.add(activityNav, "growx");
        navRail.add(settingsNav, "growx");
        navRail.add(Box.createVerticalStrut(2));
        navRail.add(themeNav, "growx");
        NavItem logout = new NavItem("logout", "Đăng xuất", this::logout);
        logout.setDanger(true);
        navRail.add(logout, "growx");
        return navRail;
    }

    private JPanel buildMiddlePanel() {
        middleHost.setBackground(UiTheme.panel());
        middleHost.setPreferredSize(new Dimension(320, 0));
        middleHost.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, UiTheme.border()));
        middleHost.add(buildConversationsPanel(), "messages");
        middleHost.add(buildContactsPanel(), "contacts");
        middleHost.add(buildActivityPanel(), "activity");
        middleHost.add(buildSettingsPanel(), "settings");
        middleCards.show(middleHost, "messages");
        return middleHost;
    }

    private JPanel buildConversationsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.panel());
        JPanel header = new JPanel(new MigLayout("insets 16 16 8 16, fillx", "[grow][]", "[]"));
        header.setOpaque(false);
        JLabel title = new JLabel("Tin nhắn");
        title.setFont(new Font("SansSerif", Font.BOLD, 23));
        title.setForeground(UiTheme.text());
        header.add(title, "growx");
        JButton group = new JButton("+");
        UiTheme.styleIcon(group, "Tạo nhóm mới");
        group.setFont(new Font("SansSerif", Font.PLAIN, 20));
        group.addActionListener(e -> openCreateGroup());
        header.add(group, "w 34!, h 34!");
        panel.add(header, BorderLayout.NORTH);

        JPanel searchWrap = new JPanel(new BorderLayout());
        searchWrap.setOpaque(false);
        searchWrap.setBorder(BorderFactory.createEmptyBorder(0, 14, 10, 14));
        UiTheme.styleTextInput(conversationSearch);
        conversationSearch.putClientProperty("JTextField.placeholderText", "Tìm cuộc trò chuyện...");
        searchWrap.add(conversationSearch, BorderLayout.CENTER);

        conversationList.setLayout(new BoxLayout(conversationList, BoxLayout.Y_AXIS));
        conversationList.setBackground(UiTheme.panel());
        conversationList.setBorder(BorderFactory.createEmptyBorder(0, 4, 12, 4));
        JScrollPane scroll = new JScrollPane(conversationList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(UiTheme.panel());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(searchWrap, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);
        panel.add(body, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildContactsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.panel());
        JPanel header = new JPanel(new MigLayout("insets 16 16 8 16, fillx", "[grow][]", "[]"));
        header.setOpaque(false);
        JLabel title = new JLabel("Danh bạ");
        title.setFont(new Font("SansSerif", Font.BOLD, 23));
        title.setForeground(UiTheme.text());
        header.add(title, "growx");
        JButton add = UiTheme.primaryButton("Kết bạn");
        add.setFont(UiTheme.FONT_SMALL.deriveFont(Font.BOLD));
        add.setToolTipText("Tìm người dùng theo tên hoặc tên đăng nhập");
        add.addActionListener(e -> openAddFriend(contactSearch.getText()));
        header.add(add, "h 32!");
        panel.add(header, BorderLayout.NORTH);

        JPanel searchWrap = new JPanel(new BorderLayout());
        searchWrap.setOpaque(false);
        searchWrap.setBorder(BorderFactory.createEmptyBorder(0, 14, 10, 14));
        UiTheme.styleTextInput(contactSearch);
        contactSearch.putClientProperty("JTextField.placeholderText", "Tìm bạn bè hoặc tên đăng nhập...");
        searchWrap.add(contactSearch, BorderLayout.CENTER);

        contactsContent.setLayout(new BoxLayout(contactsContent, BoxLayout.Y_AXIS));
        contactsContent.setBackground(UiTheme.panel());
        contactsContent.setBorder(BorderFactory.createEmptyBorder(0, 6, 12, 6));
        JScrollPane scroll = new JScrollPane(contactsContent);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(UiTheme.panel());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(searchWrap, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);
        panel.add(body, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildActivityPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.panel());
        JPanel header = new JPanel(new MigLayout("insets 16 16 8 16, fillx", "[grow][]", "[]"));
        header.setOpaque(false);
        JLabel title = new JLabel("Hoạt động");
        title.setFont(new Font("SansSerif", Font.BOLD, 23));
        title.setForeground(UiTheme.text());
        header.add(title, "growx");
        JButton refresh = UiTheme.ghostButton("Làm mới");
        refresh.setFont(UiTheme.FONT_SMALL);
        refresh.setToolTipText("Tải lại danh sách người đang trực tuyến");
        refresh.addActionListener(e -> requestOnlineUsers());
        header.add(refresh, "h 32!");
        panel.add(header, BorderLayout.NORTH);

        activityContent.setLayout(new BoxLayout(activityContent, BoxLayout.Y_AXIS));
        activityContent.setBackground(UiTheme.panel());
        activityContent.setBorder(BorderFactory.createEmptyBorder(0, 6, 12, 6));
        JScrollPane scroll = new JScrollPane(activityContent);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(UiTheme.panel());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSettingsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.panel());
        JPanel header = new JPanel(new MigLayout("insets 16 16 8 16, fillx", "[grow]", "[]"));
        header.setOpaque(false);
        JLabel title = new JLabel("Cài đặt");
        title.setFont(new Font("SansSerif", Font.BOLD, 23));
        title.setForeground(UiTheme.text());
        header.add(title);
        panel.add(header, BorderLayout.NORTH);
        settingsContent.setLayout(new BoxLayout(settingsContent, BoxLayout.Y_AXIS));
        settingsContent.setBackground(UiTheme.panel());
        settingsContent.setBorder(BorderFactory.createEmptyBorder(0, 12, 12, 12));
        JScrollPane scroll = new JScrollPane(settingsContent);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(UiTheme.panel());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildChatArea() {
        chatHost.setBackground(UiTheme.canvas());
        chatHost.add(buildEmptyPanel(), "empty");
        buildActiveChat();
        chatHost.add(activeChat, "active");
        chatCards.show(chatHost, "empty");
        return chatHost;
    }

    private JPanel buildEmptyPanel() {
        emptyPanel.setLayout(new MigLayout("insets 40, fill", "[center]", "[]8[]8[]"));
        emptyPanel.setBackground(UiTheme.canvas());
        JLabel icon = new JLabel("💬");
        icon.setFont(new Font("SansSerif", Font.PLAIN, 60));
        emptyPanel.add(icon, "center, wrap");
        JLabel title = new JLabel("Chọn một cuộc trò chuyện");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(UiTheme.text());
        emptyPanel.add(title, "center, wrap");
        JLabel subtitle = new JLabel("Tin nhắn của bạn sẽ xuất hiện ở đây. Hãy bắt đầu trò chuyện!");
        subtitle.setFont(UiTheme.FONT);
        subtitle.setForeground(UiTheme.muted());
        emptyPanel.add(subtitle, "center");
        return emptyPanel;
    }

    private void buildActiveChat() {
        activeChat.setBackground(UiTheme.canvas());
        headerPanel.setBackground(UiTheme.panel());
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(9, 16, 9, 14)));
        JPanel identity = new JPanel(new MigLayout("insets 0", "[]12[]", "[]2[]"));
        identity.setOpaque(false);
        identity.add(chatAvatar, "span 1 2, w 44!, h 44!");
        chatName.setFont(new Font("SansSerif", Font.BOLD, 16));
        chatName.setForeground(UiTheme.text());
        identity.add(chatName, "growx");
        chatStatus.setFont(UiTheme.FONT_SMALL);
        chatStatus.setForeground(UiTheme.muted());
        identity.add(chatStatus, "growx");
        headerPanel.add(identity, BorderLayout.WEST);

        JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        headerActions.setOpaque(false);
        JButton search = new JButton("🔍");
        UiTheme.styleIcon(search, "Tìm trong cuộc trò chuyện");
        search.setText("");
        search.setIcon(new UiIcon("search", 20));
        search.addActionListener(e -> toggleChatSearch());
        JButton info = new JButton("ℹ");
        UiTheme.styleIcon(info, "Thông tin hội thoại");
        info.setText("");
        info.setIcon(new UiIcon("info", 20));
        info.addActionListener(e -> toggleInfoDrawer());
        headerActions.add(search);
        headerActions.add(info);
        headerPanel.add(headerActions, BorderLayout.EAST);

        chatSearchBar.setOpaque(false);
        chatSearchBar.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        chatSearchBar.setVisible(false);
        UiTheme.styleTextInput(chatSearchField);
        chatSearchField.putClientProperty("JTextField.placeholderText", "Nhập nội dung cần tìm...");
        chatSearchBar.add(chatSearchField, BorderLayout.CENTER);
        chatSearchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { renderMessages(false); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { renderMessages(false); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { renderMessages(false); }
        });

        topNorth.setLayout(new BoxLayout(topNorth, BoxLayout.Y_AXIS));
        topNorth.setOpaque(false);
        topNorth.add(headerPanel);
        topNorth.add(chatSearchBar);
        activeChat.add(topNorth, BorderLayout.NORTH);

        messagesPanel.setLayout(new BoxLayout(messagesPanel, BoxLayout.Y_AXIS));
        messagesPanel.setBackground(UiTheme.canvas());
        messagesPanel.setBorder(BorderFactory.createEmptyBorder(12, 6, 12, 6));
        messagesCenter.setBackground(UiTheme.canvas());
        messagesCenter.add(messagesScroll, BorderLayout.CENTER);
        activeChat.add(messagesCenter, BorderLayout.CENTER);

        buildInputBar();
        activeChat.add(inputWrapper, BorderLayout.SOUTH);

        infoDrawer.setBackground(UiTheme.panel());
        infoDrawer.setPreferredSize(new Dimension(285, 0));
        infoDrawer.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, UiTheme.border()));
        infoContent.setLayout(new BoxLayout(infoContent, BoxLayout.Y_AXIS));
        infoContent.setBackground(UiTheme.panel());
        JScrollPane infoScroll = new JScrollPane(infoContent);
        infoScroll.setBorder(BorderFactory.createEmptyBorder());
        infoScroll.getViewport().setBackground(UiTheme.panel());
        infoScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        infoDrawer.add(infoScroll, BorderLayout.CENTER);
        infoDrawer.setVisible(false);
        activeChat.add(infoDrawer, BorderLayout.EAST);
    }

    private void buildInputBar() {
        inputWrapper.setBackground(UiTheme.panel());
        inputWrapper.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));

        replyBar.setOpaque(true);
        replyBar.setBackground(UiTheme.selected());
        replyBar.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 8));
        replyBar.setVisible(false);
        replyLabel.setFont(UiTheme.FONT_SMALL);
        replyLabel.setForeground(UiTheme.text());
        replyBar.add(replyLabel, BorderLayout.CENTER);
        JButton cancelReply = new JButton("✕");
        UiTheme.styleIcon(cancelReply, "Hủy trả lời");
        cancelReply.addActionListener(e -> clearReply());
        replyBar.add(cancelReply, BorderLayout.EAST);

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        top.add(replyBar);
        JPanel statusRow = new JPanel(new MigLayout("insets 2 4, fillx", "[grow][]", "[]"));
        statusRow.setOpaque(false);
        uploadStatus.setFont(UiTheme.FONT_SMALL);
        uploadStatus.setForeground(UiTheme.muted());
        statusRow.add(uploadStatus, "growx");
        recordLabel.setFont(UiTheme.FONT_SMALL.deriveFont(Font.BOLD));
        recordLabel.setForeground(UiTheme.errorText());
        statusRow.add(recordLabel);
        top.add(statusRow);

        JPanel row = new JPanel(new MigLayout("insets 0, fillx", "[]2[]2[]2[grow]6[]6[]", "[]"));
        row.setOpaque(false);
        JButton image = new JButton("🖼");
        UiTheme.styleIcon(image, "Gửi hình ảnh");
        image.setText("");
        image.setIcon(new UiIcon("image", 20));
        image.addActionListener(e -> chooseAttachment(true));
        JButton file = new JButton("📎");
        UiTheme.styleIcon(file, "Gửi tệp tin");
        file.setText("");
        file.setIcon(new UiIcon("file", 20));
        file.addActionListener(e -> chooseAttachment(false));
        JButton emoji = new JButton("😊");
        UiTheme.styleIcon(emoji, "Cảm xúc và nhãn dán");
        emoji.addActionListener(e -> new EmojiPickerPopup(this::insertEmoji, this::sendSticker).showAbove(emoji));
        row.add(image, "w 36!, h 36!");
        row.add(file, "w 36!, h 36!");
        row.add(emoji, "w 36!, h 36!");

        inputArea.setFont(UiTheme.FONT);
        inputArea.setForeground(UiTheme.text());
        inputArea.setBackground(UiTheme.input());
        inputArea.setCaretColor(UiTheme.text());
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        inputScroll = new JScrollPane(inputArea);
        inputScroll.setBorder(BorderFactory.createLineBorder(UiTheme.border(), 1, true));
        inputScroll.setPreferredSize(new Dimension(0, 52));
        row.add(inputScroll, "growx, hmin 52, hmax 104");

        micButton.setFont(new Font("SansSerif", Font.PLAIN, 18));
        micButton.setToolTipText("Ghi tin nhắn thoại");
        micButton.setText("");
        micButton.setIcon(new UiIcon("microphone", 20));
        micButton.setForeground(UiTheme.text());
        micButton.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
        micButton.setContentAreaFilled(false);
        micButton.setFocusPainted(false);
        micButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        micButton.addActionListener(e -> toggleRecording());
        row.add(micButton, "w 36!, h 36!");
        sendButton.setFont(UiTheme.FONT_BOLD);
        sendButton.setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        sendButton.addActionListener(e -> sendTextMessage());
        row.add(sendButton, "h 36!");

        inputWrapper.add(top, BorderLayout.NORTH);
        inputWrapper.add(row, BorderLayout.CENTER);
    }

    private JPanel buildStatusBar() {
        statusBar.setBackground(UiTheme.sidebar());
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(4, 12, 4, 12)));
        connectionLabel.setFont(UiTheme.FONT_SMALL);
        connectionLabel.setForeground(UiTheme.successText());
        statusBar.add(connectionLabel, BorderLayout.WEST);
        toastLabel.setFont(UiTheme.FONT_SMALL);
        toastLabel.setForeground(UiTheme.muted());
        toastLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        statusBar.add(toastLabel, BorderLayout.EAST);
        return statusBar;
    }

    private void wireEvents() {
        conversationSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refreshConversationList(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refreshConversationList(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refreshConversationList(); }
        });
        contactSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refreshContacts(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refreshContacts(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refreshContacts(); }
        });
        inputArea.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER && !e.isShiftDown()) {
                    e.consume();
                    sendTextMessage();
                }
            }
        });
        inputArea.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { inputChanged(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { inputChanged(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { inputChanged(); }
        });
        inputChanged();
        messagesScroll.getVerticalScrollBar().addAdjustmentListener(e -> {
            if (!e.getValueIsAdjusting()) maybeLoadOlderMessages();
        });
    }

    private void maybeLoadOlderMessages() {
        if (currentConversation == null || historyLoadingConversation != 0) return;
        long conversationId = currentConversation.id;
        if (!historyLoaded.contains(conversationId) || historyExhausted.contains(conversationId)) return;
        JScrollBar bar = messagesScroll.getVerticalScrollBar();
        if (bar.getValue() > 40 || bar.getMaximum() <= bar.getVisibleAmount()) return;
        List<Message> messages = session.getMessages(conversationId);
        if (messages.isEmpty()) return;
        historyLoadingConversation = conversationId;
        client.send(Packet.of(PacketType.MESSAGE_HISTORY)
                .put("conversationId", conversationId)
                .put("beforeId", messages.get(0).id)
                .put("limit", Constants.HISTORY_PAGE_SIZE));
    }

    private void refreshAll() {
        avatarHeader.refresh();
        refreshConversationList();
        refreshContacts();
        refreshActivity();
        refreshSettings();
        refreshHeader();
        if (currentConversation != null) {
            renderMessages(false);
            refreshInfoDrawer();
        }
        refreshNavBadges();
        requestOnlineUsers();
    }

    private void refreshConversationList() {
        conversationList.removeAll();
        String filter = conversationSearch.getText() == null ? "" : conversationSearch.getText().trim().toLowerCase();
        int shown = 0;
        for (Conversation conversation : session.getConversations()) {
            if (!filter.isEmpty() && !conversation.displayName().toLowerCase().contains(filter)) continue;
            ConversationItemPanel item = new ConversationItemPanel(conversation, session, this::openConversation);
            item.setSelected(currentConversation != null && currentConversation.id == conversation.id);
            item.setAlignmentX(Component.LEFT_ALIGNMENT);
            conversationList.add(item);
            conversationList.add(Box.createVerticalStrut(2));
            shown++;
        }
        if (shown == 0) {
            JLabel empty = new JLabel(filter.isEmpty() ? "Chưa có cuộc trò chuyện nào" : "Không tìm thấy cuộc trò chuyện");
            empty.setForeground(UiTheme.muted());
            empty.setFont(UiTheme.FONT_SMALL);
            empty.setBorder(BorderFactory.createEmptyBorder(30, 10, 30, 10));
            empty.setAlignmentX(Component.CENTER_ALIGNMENT);
            conversationList.add(empty);
        }
        conversationList.revalidate();
        conversationList.repaint();
        refreshNavBadges();
    }

    private void refreshContacts() {
        contactsContent.removeAll();
        List<FriendRequest> incoming = session.getIncomingRequests();
        List<FriendRequest> outgoing = session.getOutgoingRequests();
        List<User> friends = session.getFriends();
        String query = contactSearch.getText() == null ? "" : contactSearch.getText().trim();
        String filter = query.toLowerCase();
        List<User> filtered = new ArrayList<>();
        for (User friend : friends) {
            if (filter.isEmpty() || matchesUser(friend, filter)) filtered.add(friend);
        }
        contactsContent.add(sectionTitle("Lời mời kết bạn (" + incoming.size() + ")"));
        if (incoming.isEmpty()) {
            contactsContent.add(emptyHint("Không có lời mời mới"));
        } else {
            for (FriendRequest request : incoming) contactsContent.add(incomingRow(request));
        }
        contactsContent.add(sectionTitle(filter.isEmpty()
                ? "Bạn bè (" + friends.size() + ")"
                : "Kết quả (" + filtered.size() + "/" + friends.size() + ")"));
        if (friends.isEmpty()) {
            contactsContent.add(emptyHint("Bạn chưa có người bạn nào."));
            contactsContent.add(fullWidthButton("＋  Tìm và kết bạn", () -> openAddFriend("")));
        } else if (filtered.isEmpty()) {
            contactsContent.add(emptyHint("Không có bạn bè nào khớp với \"" + query + "\"."));
            contactsContent.add(fullWidthButton("Tìm \"" + query + "\" trên hệ thống",
                    () -> openAddFriend(query)));
        } else {
            for (User friend : filtered) contactsContent.add(friendRow(friend));
        }
        if (!outgoing.isEmpty()) {
            contactsContent.add(sectionTitle("Đã gửi lời mời (" + outgoing.size() + ")"));
            for (FriendRequest request : outgoing) {
                JPanel row = new JPanel(new BorderLayout());
                row.setOpaque(false);
                row.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
                JLabel label = new JLabel("Đã gửi tới " + request.targetName);
                label.setForeground(UiTheme.muted());
                label.setFont(UiTheme.FONT_SMALL);
                row.add(label, BorderLayout.CENTER);
                contactsContent.add(row);
            }
        }
        contactsContent.revalidate();
        contactsContent.repaint();
        refreshNavBadges();
    }

    private boolean matchesUser(User user, String lowerCaseQuery) {
        String name = user.displayName == null ? "" : user.displayName.toLowerCase();
        String username = user.username == null ? "" : user.username.toLowerCase();
        return name.contains(lowerCaseQuery) || username.contains(lowerCaseQuery);
    }

    private JButton fullWidthButton(String text, Runnable action) {
        JButton button = UiTheme.primaryButton(text);
        button.setFont(UiTheme.FONT_SMALL.deriveFont(Font.BOLD));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        button.addActionListener(e -> action.run());
        return button;
    }

    private void refreshActivity() {
        activityContent.removeAll();
        List<User> online = session.getOnlineUsers();
        int friendsOnline = (int) online.stream().filter(u -> "FRIENDS".equals(u.relationStatus)).count();
        activityContent.add(sectionTitle("Đang trực tuyến (" + online.size() + ")"));
        if (online.isEmpty()) {
            activityContent.add(emptyHint("Chưa có ai khác đang trực tuyến."));
            activityContent.add(emptyHint("Mời bạn bè đăng nhập hoặc tìm bạn mới."));
            activityContent.add(fullWidthButton("＋  Tìm và kết bạn", () -> openAddFriend("")));
        } else {
            if (friendsOnline == 0) {
                activityContent.add(emptyHint("Chưa có bạn bè trực tuyến. Kết bạn để nhắn tin."));
            }
            for (User user : online) activityContent.add(activityRow(user));
        }
        activityContent.revalidate();
        activityContent.repaint();
    }

    private JPanel activityRow(User user) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        row.add(new JLabel(AvatarUtil.avatar(user, 40)), BorderLayout.WEST);

        JPanel text = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow]", "[]2[]2[]"));
        text.setOpaque(false);
        JLabel name = new JLabel(user.displayName);
        name.setFont(UiTheme.FONT_BOLD);
        name.setForeground(UiTheme.text());
        text.add(name, "growx");
        JLabel username = new JLabel("@" + user.username);
        username.setFont(UiTheme.FONT_SMALL);
        username.setForeground(UiTheme.muted());
        text.add(username, "growx");
        JLabel status = new JLabel("BUSY".equals(user.status) ? "● Đang bận" : "● Trực tuyến");
        status.setFont(UiTheme.FONT_SMALL);
        status.setForeground(UiTheme.successText());
        text.add(status, "growx");
        row.add(text, BorderLayout.CENTER);

        String relation = user.relationStatus == null ? "NONE" : user.relationStatus;
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        switch (relation) {
            case "FRIENDS" -> {
                JButton chat = UiTheme.primaryButton("Nhắn tin");
                chat.setFont(UiTheme.FONT_SMALL);
                chat.addActionListener(e -> openChatWith(user));
                actions.add(chat);
            }
            case "OUTGOING" -> {
                JButton pending = UiTheme.ghostButton("Đã gửi");
                pending.setFont(UiTheme.FONT_SMALL);
                pending.setEnabled(false);
                actions.add(pending);
            }
            case "INCOMING" -> {
                JButton accept = UiTheme.primaryButton("Chấp nhận");
                accept.setFont(UiTheme.FONT_SMALL);
                accept.addActionListener(e -> client.send(Packet.of(PacketType.FRIEND_RESPOND)
                        .put("requestId", user.pendingRequestId).put("accept", true)));
                actions.add(accept);
            }
            default -> {
                JButton add = UiTheme.primaryButton("Kết bạn");
                add.setFont(UiTheme.FONT_SMALL);
                add.addActionListener(e -> {
                    client.send(Packet.of(PacketType.FRIEND_REQUEST).put("targetUserId", user.id));
                    add.setEnabled(false);
                    add.setText("Đã gửi");
                    showToast("Đã gửi lời mời kết bạn tới " + user.displayName, false);
                });
                actions.add(add);
            }
        }
        row.add(actions, BorderLayout.SOUTH);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private void requestOnlineUsers() {
        if (loggedOut || client == null) return;
        client.send(Packet.of(PacketType.USER_ONLINE));
    }

    private JLabel sectionTitle(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UiTheme.FONT_BOLD);
        label.setForeground(UiTheme.muted());
        label.setBorder(BorderFactory.createEmptyBorder(14, 10, 5, 10));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JLabel emptyHint(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UiTheme.FONT_SMALL);
        label.setForeground(UiTheme.muted());
        label.setBorder(BorderFactory.createEmptyBorder(8, 12, 12, 10));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JPanel incomingRow(FriendRequest request) {
        JPanel row = new JPanel(new BorderLayout(10, 4));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        row.add(new JLabel(AvatarUtil.avatar(request.requesterName, request.requesterAvatar,
                request.requesterAvatarData, 42)), BorderLayout.WEST);
        JPanel text = new JPanel(new MigLayout("insets 0, wrap 1", "[grow]", "[]2[]"));
        text.setOpaque(false);
        JLabel name = new JLabel(request.requesterName);
        name.setFont(UiTheme.FONT_BOLD);
        name.setForeground(UiTheme.text());
        text.add(name);
        JLabel username = new JLabel("@" + request.requesterUsername);
        username.setFont(UiTheme.FONT_SMALL);
        username.setForeground(UiTheme.muted());
        text.add(username);
        row.add(text, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        actions.setOpaque(false);
        JButton accept = UiTheme.primaryButton("Chấp nhận");
        accept.setFont(UiTheme.FONT_SMALL);
        accept.addActionListener(e -> client.send(Packet.of(PacketType.FRIEND_RESPOND)
                .put("requestId", request.id).put("accept", true)));
        JButton decline = UiTheme.ghostButton("Từ chối");
        decline.setFont(UiTheme.FONT_SMALL);
        decline.addActionListener(e -> client.send(Packet.of(PacketType.FRIEND_RESPOND)
                .put("requestId", request.id).put("accept", false)));
        actions.add(accept);
        actions.add(decline);
        row.add(actions, BorderLayout.SOUTH);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private JPanel friendRow(User friend) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        row.add(new JLabel(AvatarUtil.avatar(friend, 40)), BorderLayout.WEST);
        JPanel text = new JPanel(new MigLayout("insets 0, wrap 1", "[grow]", "[]2[]2[]"));
        text.setOpaque(false);
        JLabel name = new JLabel(friend.displayName);
        name.setFont(UiTheme.FONT_BOLD);
        name.setForeground(UiTheme.text());
        text.add(name);
        JLabel username = new JLabel("@" + friend.username);
        username.setFont(UiTheme.FONT_SMALL);
        username.setForeground(UiTheme.muted());
        text.add(username);
        JLabel status = new JLabel(friend.isOnline() ? "● Trực tuyến" : "○ Ngoại tuyến");
        status.setFont(UiTheme.FONT_SMALL);
        status.setForeground(friend.isOnline() ? UiTheme.successText() : UiTheme.muted());
        text.add(status);
        row.add(text, BorderLayout.CENTER);
        MouseAdapter open = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                openChatWith(friend);
            }
        };
        row.addMouseListener(open);
        for (Component component : row.getComponents()) component.addMouseListener(open);
        for (Component component : text.getComponents()) component.addMouseListener(open);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private void refreshSettings() {
        settingsContent.removeAll();
        User user = session.getCurrentUser();
        JPanel profile = new JPanel(new MigLayout("insets 14 10, fillx, wrap 2", "[]14[grow]", "[]2[]2[]"));
        profile.setOpaque(false);
        profile.setAlignmentX(Component.LEFT_ALIGNMENT);
        profile.add(new JLabel(AvatarUtil.avatar(user, 58)), "span 1 3, w 58!, h 58!");
        JLabel name = new JLabel(user.displayName);
        name.setFont(UiTheme.FONT_TITLE.deriveFont(18f));
        name.setForeground(UiTheme.text());
        profile.add(name, "growx");
        JLabel username = new JLabel("@" + user.username);
        username.setFont(UiTheme.FONT_SMALL);
        username.setForeground(UiTheme.muted());
        profile.add(username, "growx");
        JLabel status = new JLabel("● " + ("BUSY".equals(user.status) ? "Đang bận" : "Trực tuyến"));
        status.setFont(UiTheme.FONT_SMALL);
        status.setForeground(UiTheme.successText());
        profile.add(status, "growx");
        profile.setMaximumSize(new Dimension(Integer.MAX_VALUE, profile.getPreferredSize().height));
        settingsContent.add(profile);
        settingsContent.add(settingsButton("👤  Chỉnh sửa hồ sơ", this::openProfile));
        settingsContent.add(settingsButton("🌓  Chuyển giao diện sáng/tối", this::toggleTheme));
        settingsContent.add(sectionTitle("Kết nối"));
        JPanel connection = new JPanel(new MigLayout("insets 8 10, fillx, wrap 1", "[grow]", "[]3[]3[]"));
        connection.setOpaque(false);
        connection.setAlignmentX(Component.LEFT_ALIGNMENT);
        connection.add(infoLine("Máy chủ", client.getHost() + ":" + client.getPort()));
        connection.add(infoLine("Giao thức", "TCP • Length-prefixed framing"));
        connection.add(infoLine("Phiên bản", Constants.APP_VERSION));
        connection.setMaximumSize(new Dimension(Integer.MAX_VALUE, connection.getPreferredSize().height));
        settingsContent.add(connection);
        settingsContent.add(sectionTitle("Tài khoản"));
        settingsContent.add(settingsButton("🚪  Đăng xuất", this::logout));
        settingsContent.revalidate();
        settingsContent.repaint();
    }

    private JButton settingsButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setFont(UiTheme.FONT);
        button.setForeground(UiTheme.text());
        button.setBackground(UiTheme.panel());
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.addActionListener(e -> action.run());
        return button;
    }

    private JLabel infoLine(String label, String value) {
        JLabel line = new JLabel(label + ": " + value);
        line.setFont(UiTheme.FONT_SMALL);
        line.setForeground(UiTheme.muted());
        return line;
    }

    private void refreshNavBadges() {
        messagesNav.setBadge(session.totalUnread());
        contactsNav.setBadge(session.getIncomingRequests().size());
    }

    private void showMiddle(String card) {
        currentMiddleCard = card;
        middleCards.show(middleHost, card);
        messagesNav.setActive("messages".equals(card));
        contactsNav.setActive("contacts".equals(card));
        activityNav.setActive("activity".equals(card));
        settingsNav.setActive("settings".equals(card));
        if ("contacts".equals(card)) refreshContacts();
        if ("activity".equals(card)) {
            refreshActivity();
            requestOnlineUsers();
        }
        if ("settings".equals(card)) refreshSettings();
    }

    private void openConversation(Conversation conversation) {
        if (conversation == null) return;
        Conversation latest = session.getConversation(conversation.id);
        currentConversation = latest == null ? conversation : latest;
        session.setActiveConversationId(currentConversation.id);
        refreshConversationList();
        chatCards.show(chatHost, "active");
        chatSearchField.setText("");
        chatSearchBar.setVisible(false);
        refreshHeader();
        refreshInfoDrawer();
        if (historyLoaded.add(currentConversation.id)) {
            historyLoadingConversation = currentConversation.id;
            client.send(Packet.of(PacketType.MESSAGE_HISTORY)
                    .put("conversationId", currentConversation.id)
                    .put("beforeId", 0)
                    .put("limit", Constants.HISTORY_PAGE_SIZE));
        }
        renderMessages(true);
        sendReadReceipt();
        SwingUtilities.invokeLater(() -> inputArea.requestFocusInWindow());
    }

    private void refreshHeader() {
        if (currentConversation == null) return;
        Conversation conversation = session.getConversation(currentConversation.id);
        if (conversation == null) {
            currentConversation = null;
            chatCards.show(chatHost, "empty");
            return;
        }
        currentConversation = conversation;
        chatName.setText(conversation.displayName());
        String avatar = conversation.isGroup() ? conversation.avatarPath : conversation.otherAvatar;
        String avatarData = conversation.isGroup() ? null : conversation.otherAvatarData;
        chatAvatar.setIcon(AvatarUtil.avatar(conversation.displayName(), avatar, avatarData, 44));
        refreshHeaderStatus();
        setTitle(Constants.APP_NAME + " • " + conversation.displayName());
    }

    private void refreshHeaderStatus() {
        if (currentConversation == null) return;
        String typing = session.typingText(currentConversation.id);
        if (!typing.isEmpty()) {
            chatStatus.setText(typing);
            chatStatus.setForeground(UiTheme.accentText());
            return;
        }
        chatStatus.setText(currentConversation.statusText());
        boolean online = !currentConversation.isGroup() && "ONLINE".equals(currentConversation.otherStatus);
        chatStatus.setForeground(online ? UiTheme.successText() : UiTheme.muted());
    }

    private void renderMessages(boolean forceScroll) {
        if (currentConversation == null) return;
        JScrollBar bar = messagesScroll.getVerticalScrollBar();
        boolean nearBottom = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 120;
        messagesPanel.removeAll();
        List<Message> messages = session.getMessages(currentConversation.id);
        String filter = chatSearchField.getText() == null ? "" : chatSearchField.getText().trim().toLowerCase();
        Message previous = null;
        int shown = 0;
        for (Message message : messages) {
            if (!matchesSearch(message, filter)) continue;
            boolean own = message.senderId == session.getCurrentUser().id;
            User sender = session.findUser(message.senderId);
            if (sender == null) {
                sender = new User(message.senderId, "", message.senderName == null ? "Người dùng" : message.senderName);
                sender.avatarPath = message.senderAvatar;
            }
            boolean grouped = previous != null && previous.senderId == message.senderId
                    && !"SYSTEM".equals(message.msgType) && !"SYSTEM".equals(previous.msgType)
                    && withinFiveMinutes(previous, message);
            File imageFile = null;
            File audioFile = null;
            Attachment attachment = message.firstAttachment();
            if (attachment != null) {
                imageFile = client.getCachedFile(attachment.id);
                audioFile = imageFile;
                if ((("IMAGE".equals(message.msgType) || "VOICE".equals(message.msgType)))
                        && imageFile == null && !failedDownloads.contains(attachment.id)
                        && requestedDownloads.add(attachment.id)) {
                    autoDownload(attachment);
                }
            }
            ChatBubblePanel bubble = new ChatBubblePanel(message, own, grouped, sender,
                    session.getCurrentUser(), imageFile, audioFile, new BubbleActions());
            bubble.setAlignmentX(Component.LEFT_ALIGNMENT);
            messagesPanel.add(bubble);
            previous = message;
            shown++;
        }
        if (shown == 0) {
            JLabel empty = new JLabel(filter.isEmpty() ? "Chưa có tin nhắn. Hãy gửi lời chào đầu tiên!"
                    : "Không tìm thấy tin nhắn phù hợp");
            empty.setFont(UiTheme.FONT);
            empty.setForeground(UiTheme.muted());
            empty.setBorder(BorderFactory.createEmptyBorder(40, 0, 40, 0));
            empty.setAlignmentX(Component.CENTER_ALIGNMENT);
            messagesPanel.add(empty);
        }
        messagesPanel.revalidate();
        messagesPanel.repaint();
        if (forceScroll || nearBottom) {
            SwingUtilities.invokeLater(() -> messagesScroll.getVerticalScrollBar().setValue(
                    messagesScroll.getVerticalScrollBar().getMaximum()));
        }
    }

    private boolean withinFiveMinutes(Message a, Message b) {
        Instant first = DateTimeUtils.parseSql(a.createdAt);
        Instant second = DateTimeUtils.parseSql(b.createdAt);
        return Math.abs(Duration.between(first, second).toSeconds()) <= 300;
    }

    private boolean matchesSearch(Message message, String filter) {
        if (filter == null || filter.isEmpty()) return true;
        if (message.content != null && message.content.toLowerCase().contains(filter)) return true;
        if (message.senderName != null && message.senderName.toLowerCase().contains(filter)) return true;
        Attachment attachment = message.firstAttachment();
        return attachment != null && attachment.fileName != null
                && attachment.fileName.toLowerCase().contains(filter);
    }

    private void autoDownload(Attachment attachment) {
        client.downloadAttachment(attachment, false, new TcpClient.DownloadCallback() {
            @Override
            public void onProgress(long received, long total) {
            }

            @Override
            public void onComplete(File file) {
            }

            @Override
            public void onError(String message) {
                SwingUtilities.invokeLater(() -> {
                    failedDownloads.add(attachment.id);
                    requestedDownloads.remove(attachment.id);
                    showToast("Không thể tải " + attachment.fileName + ": " + message, true);
                });
            }
        });
    }

    private void sendReadReceipt() {
        if (currentConversation == null) return;
        List<Message> messages = session.getMessages(currentConversation.id);
        if (messages.isEmpty()) return;
        long lastId = messages.get(messages.size() - 1).id;
        long previous = lastReadSent.getOrDefault(currentConversation.id, 0L);
        if (lastId > previous) {
            lastReadSent.put(currentConversation.id, lastId);
            client.send(Packet.of(PacketType.READ_RECEIPT)
                    .put("conversationId", currentConversation.id)
                    .put("messageId", lastId));
        }
    }

    private void sendTextMessage() {
        if (currentConversation == null) return;
        String text = inputArea.getText().trim();
        if (text.isEmpty()) return;
        Packet packet = Packet.of(PacketType.MESSAGE_SEND)
                .put("conversationId", currentConversation.id)
                .put("msgType", "TEXT")
                .put("content", text);
        if (replyTo != null) packet.put("replyToId", replyTo.id);
        client.send(packet);
        inputArea.setText("");
        clearReply();
        sendTyping(false);
    }

    private void inputChanged() {
        sendButton.setEnabled(!inputArea.getText().trim().isEmpty());
        if (inputScroll != null) {
            int lines = Math.max(2, inputArea.getLineCount());
            int height = Math.min(104, 18 + lines * inputArea.getFontMetrics(inputArea.getFont()).getHeight());
            inputScroll.setPreferredSize(new Dimension(0, Math.max(52, height)));
            inputWrapper.revalidate();
        }
        onTypingChanged();
    }

    private void sendSticker(String stickerId) {
        if (currentConversation == null) return;
        Packet packet = Packet.of(PacketType.MESSAGE_SEND)
                .put("conversationId", currentConversation.id)
                .put("msgType", "STICKER")
                .put("content", stickerId);
        if (replyTo != null) packet.put("replyToId", replyTo.id);
        client.send(packet);
        clearReply();
    }

    private void insertEmoji(String emoji) {
        inputArea.insert(emoji, inputArea.getCaretPosition());
        inputArea.requestFocusInWindow();
    }

    private void setReply(Message message) {
        if (message == null) return;
        replyTo = message;
        String preview = message.recalled ? "Tin nhắn đã được thu hồi" : switch (message.msgType) {
            case "IMAGE" -> "[Hình ảnh]";
            case "FILE" -> "[Tệp tin]";
            case "VOICE" -> "[Tin nhắn thoại]";
            case "STICKER" -> "[Nhãn dán]";
            default -> message.content == null ? "" : message.content.replace('\n', ' ');
        };
        if (preview.length() > 80) preview = preview.substring(0, 79) + "…";
        replyLabel.setText("Đang trả lời " + message.senderName + ": " + preview);
        replyBar.setVisible(true);
        inputArea.requestFocusInWindow();
    }

    private void clearReply() {
        replyTo = null;
        replyBar.setVisible(false);
        replyLabel.setText("");
    }

    private void chooseAttachment(boolean image) {
        if (currentConversation == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(image ? "Chọn hình ảnh" : "Chọn tệp tin");
        if (image) {
            chooser.setFileFilter(new FileNameExtensionFilter("Hình ảnh (JPG, PNG, GIF, WEBP)",
                    "jpg", "jpeg", "png", "gif", "webp", "bmp"));
        }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file.length() > Constants.MAX_FILE_SIZE) {
            JOptionPane.showMessageDialog(this, "Tệp tin tối đa 25 MB", "Tệp quá lớn",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        String caption = inputArea.getText().trim();
        Long replyId = replyTo == null ? null : replyTo.id;
        uploadFile(currentConversation.id, file, image ? "IMAGE" : "FILE", caption, replyId, 0);
        inputArea.setText("");
        clearReply();
    }

    private void uploadFile(long conversationId, File file, String msgType, String caption, Long replyId,
                            int durationSec) {
        if (conversationId <= 0) return;
        uploadStatus.setForeground(UiTheme.muted());
        uploadStatus.setText("Đang gửi " + file.getName() + "...");
        client.uploadFile(file, "CHAT", conversationId, msgType, replyId, durationSec, caption,
                new TcpClient.UploadCallback() {
                    @Override
                    public void onProgress(long sent, long total) {
                        int percent = (int) (sent * 100 / Math.max(1, total));
                        SwingUtilities.invokeLater(() -> uploadStatus.setText(percent >= 100
                                ? "Đang hoàn tất " + file.getName() + "..."
                                : "Đang gửi " + file.getName() + " • " + percent + "%"));
                    }

                    @Override
                    public void onComplete() {
                        SwingUtilities.invokeLater(() -> {
                            uploadStatus.setForeground(UiTheme.successText());
                            uploadStatus.setText("Đã gửi " + file.getName());
                            Timer timer = new Timer(2500, e -> {
                                if (uploadStatus.getText().equals("Đã gửi " + file.getName()))
                                    uploadStatus.setText(" ");
                            });
                            timer.setRepeats(false);
                            timer.start();
                        });
                    }

                    @Override
                    public void onError(String message) {
                        SwingUtilities.invokeLater(() -> {
                            uploadStatus.setForeground(UiTheme.errorText());
                            uploadStatus.setText(message);
                            JOptionPane.showMessageDialog(MainChatFrame.this, message,
                                    "Không thể gửi tệp", JOptionPane.ERROR_MESSAGE);
                        });
                    }
                });
    }

    private void toggleRecording() {
        if (recorder != null && recorder.isRecording()) {
            stopRecording();
            return;
        }
        if (currentConversation == null) return;
        if (!AudioRecorderUtil.isMicrophoneAvailable()) {
            JOptionPane.showMessageDialog(this, "Không tìm thấy micro trên thiết bị của bạn.",
                    "Không thể ghi âm", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Path dir = Path.of(System.getProperty("user.home"), ".zalochat", "recordings");
            Files.createDirectories(dir);
            recordingFile = dir.resolve("voice_" + System.currentTimeMillis() + ".wav").toFile();
            recordingReply = replyTo;
            recordingConversationId = currentConversation.id;
            recorder = new AudioRecorderUtil();
            recorder.start(recordingFile);
            micButton.setText("■");
            micButton.setIcon(null);
            micButton.setForeground(UiTheme.errorText());
            recordLabel.setText("● 0:00");
            recordingTimer = new Timer(300, e -> {
                int elapsed = recorder == null ? 0 : recorder.elapsedSeconds();
                recordLabel.setText("● " + DateTimeUtils.duration(elapsed) + " • Nhấn ⏹ để gửi");
            });
            recordingTimer.start();
            showToast("Đang ghi âm tin nhắn thoại...", false);
        } catch (Exception e) {
            recorder = null;
            resetRecordingUi();
            JOptionPane.showMessageDialog(this, "Không thể bắt đầu ghi âm: " + e.getMessage(),
                    "Lỗi micro", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void stopRecording() {
        if (recorder == null) return;
        recordingTimer.stop();
        try {
            AudioRecorderUtil.RecordingResult result = recorder.stop();
            recorder = null;
            resetRecordingUi();
            if (recordingConversationId > 0) {
                Long replyId = recordingReply == null ? null : recordingReply.id;
                uploadFile(recordingConversationId, result.file(), "VOICE", "", replyId, result.durationSec());
                showToast("Đã gửi tin nhắn thoại " + DateTimeUtils.duration(result.durationSec()), false);
            }
        } catch (Exception e) {
            recorder = null;
            resetRecordingUi();
            JOptionPane.showMessageDialog(this, e.getMessage(), "Không thể gửi tin nhắn thoại",
                    JOptionPane.ERROR_MESSAGE);
        } finally {
            recordingReply = null;
            recordingFile = null;
            recordingConversationId = 0;
        }
    }

    private void resetRecordingUi() {
        micButton.setText("");
        micButton.setIcon(new UiIcon("microphone", 20));
        micButton.setForeground(UiTheme.text());
        recordLabel.setText(" ");
        if (recordingTimer != null) recordingTimer.stop();
    }

    private void onTypingChanged() {
        if (currentConversation == null) return;
        String text = inputArea.getText();
        if (!text.isEmpty()) {
            sendTyping(true);
            if (typingStopTimer != null) typingStopTimer.stop();
            typingStopTimer = new Timer(2500, e -> sendTyping(false));
            typingStopTimer.setRepeats(false);
            typingStopTimer.start();
        } else {
            sendTyping(false);
        }
    }

    private void sendTyping(boolean typing) {
        if (currentConversation == null) return;
        client.send(Packet.of(PacketType.TYPING)
                .put("conversationId", currentConversation.id)
                .put("typing", typing));
    }

    private void toggleChatSearch() {
        boolean visible = !chatSearchBar.isVisible();
        chatSearchBar.setVisible(visible);
        if (visible) {
            chatSearchField.requestFocusInWindow();
        } else {
            chatSearchField.setText("");
        }
        activeChat.revalidate();
        activeChat.repaint();
    }

    private void toggleInfoDrawer() {
        infoVisible = !infoVisible;
        infoDrawer.setVisible(infoVisible);
        if (infoVisible) refreshInfoDrawer();
        activeChat.revalidate();
        activeChat.repaint();
    }

    private void refreshInfoDrawer() {
        if (!infoVisible || currentConversation == null) return;
        infoContent.removeAll();
        Conversation conversation = session.getConversation(currentConversation.id);
        if (conversation == null) return;
        currentConversation = conversation;
        JPanel top = new JPanel(new MigLayout("insets 20 14 12 14, fillx, wrap 1", "[center]", "[]10[]4[]4[]12[]"));
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        String avatar = conversation.isGroup() ? conversation.avatarPath : conversation.otherAvatar;
        String avatarData = conversation.isGroup() ? null : conversation.otherAvatarData;
        JLabel avatarLabel = new JLabel(AvatarUtil.avatar(conversation.displayName(), avatar, avatarData, 88));
        top.add(avatarLabel, "center");
        JLabel name = new JLabel(conversation.displayName());
        name.setFont(new Font("SansSerif", Font.BOLD, 19));
        name.setForeground(UiTheme.text());
        top.add(name, "center");
        JLabel status = new JLabel(conversation.statusText());
        status.setFont(UiTheme.FONT_SMALL);
        status.setForeground(conversation.isGroup() ? UiTheme.muted()
                : ("ONLINE".equals(conversation.otherStatus) ? UiTheme.successText() : UiTheme.muted()));
        top.add(status, "center");
        if (conversation.isGroup()) {
            JButton manage = UiTheme.ghostButton("Quản lý nhóm");
            manage.addActionListener(e -> openGroupInfo());
            top.add(manage, "center");
        } else {
            User other = session.findUser(conversation.otherUserId);
            JLabel username = new JLabel(other == null ? "" : "@" + other.username);
            username.setFont(UiTheme.FONT_SMALL);
            username.setForeground(UiTheme.muted());
            top.add(username, "center");
            JLabel bio = new JLabel("<html><div style='text-align:center;width:220px'>"
                    + escape(other == null || other.bio == null ? "Chưa có tiểu sử" : other.bio) + "</div></html>");
            bio.setFont(UiTheme.FONT_SMALL);
            bio.setForeground(UiTheme.muted());
            top.add(bio, "center");
        }
        infoContent.add(top);
        if (conversation.isGroup()) {
            infoContent.add(sectionTitle("Thành viên (" + conversation.members.size() + ")"));
            for (User member : conversation.members) {
                JPanel row = new JPanel(new MigLayout("insets 6 14, fillx", "[]10[grow][]", "[]"));
                row.setOpaque(false);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                row.add(new JLabel(AvatarUtil.avatar(member, 34)), "w 34!, h 34!");
                JLabel memberName = new JLabel(member.displayName);
                memberName.setFont(UiTheme.FONT);
                memberName.setForeground(UiTheme.text());
                row.add(memberName, "growx");
                if (conversation.adminIds.contains(member.id)) {
                    JLabel role = new JLabel("QTV");
                    role.setFont(new Font("SansSerif", Font.BOLD, 9));
                    role.setForeground(UiTheme.accentText());
                    row.add(role);
                }
                infoContent.add(row);
            }
        }
        infoContent.revalidate();
        infoContent.repaint();
    }

    private String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void openChatWith(User user) {
        for (Conversation conversation : session.getConversations()) {
            if (!conversation.isGroup() && conversation.otherUserId == user.id) {
                openConversation(conversation);
                showMiddle("messages");
                return;
            }
        }
        client.send(Packet.of(PacketType.CONVERSATION_CREATE).put("otherUserId", user.id));
        showToast("Đang mở cuộc trò chuyện với " + user.displayName + "...", false);
    }

    private void openAddFriend() {
        openAddFriend("");
    }

    private void openAddFriend(String initialQuery) {
        String query = initialQuery == null ? "" : initialQuery.trim();
        if (addFriendDialog != null && addFriendDialog.isDisplayable()) {
            addFriendDialog.toFront();
            if (!query.isEmpty()) addFriendDialog.searchFor(query);
            return;
        }
        addFriendDialog = new AddFriendDialog(this, new AddFriendDialog.Actions() {
            @Override
            public void search(String query) {
                client.send(Packet.of(PacketType.USER_SEARCH).put("query", query));
            }

            @Override
            public void addFriend(User user) {
                client.send(Packet.of(PacketType.FRIEND_REQUEST).put("targetUserId", user.id));
                showToast("Đã gửi lời mời kết bạn tới " + user.displayName, false);
            }

            @Override
            public void respond(long requestId, boolean accept) {
                client.send(Packet.of(PacketType.FRIEND_RESPOND)
                        .put("requestId", requestId).put("accept", accept));
            }

            @Override
            public void openChat(User user) {
                openChatWith(user);
            }
        }, query);
        addFriendDialog.setVisible(true);
    }

    private void openCreateGroup() {
        List<User> friends = session.getFriends();
        if (friends.size() < 2) {
            JOptionPane.showMessageDialog(this, "Bạn cần ít nhất 2 người bạn để tạo nhóm.",
                    "Chưa đủ bạn bè", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        createGroupDialog = new CreateGroupDialog(this, friends, (name, memberIds) ->
                client.send(Packet.of(PacketType.GROUP_CREATE)
                        .put("name", name).put("memberIds", memberIds)));
        createGroupDialog.setVisible(true);
    }

    private void openProfile() {
        if (profileDialog != null && profileDialog.isDisplayable()) {
            profileDialog.toFront();
            return;
        }
        profileDialog = new ProfileDialog(this, session.getCurrentUser(), client);
        profileDialog.setVisible(true);
    }

    private void openGroupInfo() {
        if (currentConversation == null || !currentConversation.isGroup()) return;
        if (groupInfoDialog != null && groupInfoDialog.isDisplayable()) {
            groupInfoDialog.setConversation(currentConversation);
            groupInfoDialog.toFront();
            return;
        }
        groupInfoDialog = new GroupInfoDialog(this, currentConversation, session.getCurrentUser(),
                session.getFriends(), new GroupInfoDialog.Actions() {
            private final long conversationId = currentConversation.id;

            @Override
            public void rename(String name) {
                client.send(Packet.of(PacketType.GROUP_UPDATE)
                        .put("conversationId", conversationId)
                        .put("action", "RENAME").put("value", name));
            }

            @Override
            public void addMembers(List<Long> memberIds) {
                client.send(Packet.of(PacketType.GROUP_UPDATE)
                        .put("conversationId", conversationId)
                        .put("action", "ADD").put("memberIds", memberIds));
            }

            @Override
            public void kick(long userId) {
                client.send(Packet.of(PacketType.GROUP_UPDATE)
                        .put("conversationId", conversationId)
                        .put("action", "KICK").put("targetUserId", userId));
            }

            @Override
            public void leave() {
                client.send(Packet.of(PacketType.GROUP_LEAVE)
                        .put("conversationId", conversationId));
            }
        });
        groupInfoDialog.setVisible(true);
    }

    private void forwardMessage(Message message) {
        List<Conversation> conversations = session.getConversations();
        if (conversations.isEmpty()) {
            showToast("Chưa có cuộc trò chuyện để chuyển tiếp", true);
            return;
        }
        String[] names = new String[conversations.size()];
        for (int i = 0; i < conversations.size(); i++) names[i] = conversations.get(i).displayName();
        String choice = (String) JOptionPane.showInputDialog(this, "Chọn cuộc trò chuyện để chuyển tiếp:",
                "Chuyển tiếp tin nhắn", JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (choice == null) return;
        for (Conversation conversation : conversations) {
            if (conversation.displayName().equals(choice)) {
                client.send(Packet.of(PacketType.MESSAGE_FORWARD)
                        .put("messageId", message.id)
                        .put("conversationId", conversation.id));
                showToast("Đã chuyển tiếp tới " + conversation.displayName(), false);
                return;
            }
        }
    }

    private void downloadAttachment(Message message, Attachment attachment, boolean saveToDownloads) {
        uploadStatus.setForeground(UiTheme.muted());
        uploadStatus.setText("Đang tải " + attachment.fileName + "...");
        client.downloadAttachment(attachment, saveToDownloads, new TcpClient.DownloadCallback() {
            @Override
            public void onProgress(long received, long total) {
                int percent = (int) (received * 100 / Math.max(1, total));
                SwingUtilities.invokeLater(() -> uploadStatus.setText("Đang tải "
                        + attachment.fileName + " • " + percent + "%"));
            }

            @Override
            public void onComplete(File file) {
                SwingUtilities.invokeLater(() -> {
                    uploadStatus.setForeground(UiTheme.successText());
                    uploadStatus.setText(saveToDownloads ? "Đã lưu: " + file.getAbsolutePath() : "Đã tải xong");
                });
            }

            @Override
            public void onError(String error) {
                SwingUtilities.invokeLater(() -> {
                    failedDownloads.add(attachment.id);
                    uploadStatus.setForeground(UiTheme.errorText());
                    uploadStatus.setText(error);
                    showToast(error, true);
                });
            }
        });
    }

    private void toggleTheme() {
        UiTheme.toggle(this);
        themeNav.setIcon("theme");
        navRail.setBackground(UiTheme.sidebar());
        middleHost.setBackground(UiTheme.panel());
        conversationList.setBackground(UiTheme.panel());
        contactsContent.setBackground(UiTheme.panel());
        settingsContent.setBackground(UiTheme.panel());
        chatHost.setBackground(UiTheme.canvas());
        activeChat.setBackground(UiTheme.canvas());
        messagesCenter.setBackground(UiTheme.canvas());
        messagesPanel.setBackground(UiTheme.canvas());
        messagesScroll.getViewport().setBackground(UiTheme.canvas());
        emptyPanel.setBackground(UiTheme.canvas());
        inputWrapper.setBackground(UiTheme.panel());
        headerPanel.setBackground(UiTheme.panel());
        infoDrawer.setBackground(UiTheme.panel());
        infoContent.setBackground(UiTheme.panel());
        statusBar.setBackground(UiTheme.sidebar());
        avatarHeader.repaint();
        refreshAll();
        showMiddle(currentMiddleCard);
    }

    private void showToast(String message, boolean error) {
        toastLabel.setText(message);
        toastLabel.setForeground(error ? UiTheme.errorText() : UiTheme.muted());
        if (toastTimer != null) toastTimer.stop();
        toastTimer = new Timer(4500, e -> toastLabel.setText(" "));
        toastTimer.setRepeats(false);
        toastTimer.start();
    }

    private void logout() {
        int result = JOptionPane.showConfirmDialog(this, "Bạn có chắc muốn đăng xuất?",
                "Đăng xuất", JOptionPane.YES_NO_OPTION);
        if (result != JOptionPane.YES_OPTION) return;
        loggedOut = true;
        stopRecordingSilently();
        client.send(Packet.of(PacketType.LOGOUT));
        client.close();
        dispose();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }

    private void confirmExit() {
        int result = JOptionPane.showConfirmDialog(this, "Đăng xuất và thoát ZaloChat?",
                "Thoát ứng dụng", JOptionPane.YES_NO_OPTION);
        if (result == JOptionPane.YES_OPTION) logoutWithoutConfirm();
    }

    private void logoutWithoutConfirm() {
        loggedOut = true;
        stopRecordingSilently();
        client.send(Packet.of(PacketType.LOGOUT));
        client.close();
        dispose();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }

    private void stopRecordingSilently() {
        if (recorder != null) {
            recorder.cancel();
            recorder = null;
        }
        if (recordingTimer != null) recordingTimer.stop();
        recordingReply = null;
        recordingFile = null;
        recordingConversationId = 0;
        resetRecordingUi();
    }

    private void stopTimers() {
        if (headerTimer != null) headerTimer.stop();
        if (activityTimer != null) activityTimer.stop();
        if (typingStopTimer != null) typingStopTimer.stop();
        if (toastTimer != null) toastTimer.stop();
    }

    private void handleDisconnected(Throwable cause) {
        if (loggedOut) return;
        loggedOut = true;
        stopRecordingSilently();
        String message = cause == null ? "Mất kết nối tới máy chủ" : cause.getMessage();
        JOptionPane.showMessageDialog(this, message, "Mất kết nối", JOptionPane.ERROR_MESSAGE);
        client.close();
        dispose();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }

    @Override
    public void onPacket(Packet packet) {
        SwingUtilities.invokeLater(() -> handlePacket(packet));
    }

    private void handlePacket(Packet packet) {
        switch (packet.getType()) {
            case CONVERSATION_NEW -> {
                Conversation conversation = packet.getObject("conversation", Conversation.class);
                if (conversation != null) {
                    session.upsertConversation(conversation);
                    if (currentConversation != null && currentConversation.id == conversation.id) {
                        currentConversation = conversation;
                        refreshHeader();
                        refreshInfoDrawer();
                    }
                    refreshConversationList();
                    if (groupInfoDialog != null && groupInfoDialog.isDisplayable()
                            && currentConversation != null && currentConversation.id == conversation.id) {
                        groupInfoDialog.setConversation(conversation);
                    }
                }
            }
            case CONVERSATION_CREATED -> {
                Conversation conversation = packet.getObject("conversation", Conversation.class);
                if (conversation != null) {
                    session.upsertConversation(conversation);
                    if (createGroupDialog != null) {
                        createGroupDialog.setBusy(false);
                        createGroupDialog.dispose();
                        createGroupDialog = null;
                    }
                    refreshConversationList();
                    openConversation(conversation);
                    showMiddle("messages");
                }
            }
            case MESSAGE_NEW -> {
                Message message = packet.getObject("message", Message.class);
                if (message == null) break;
                session.addMessage(message);
                if (currentConversation != null && currentConversation.id == message.conversationId) {
                    renderMessages(false);
                    sendReadReceipt();
                } else {
                    refreshConversationList();
                }
                refreshNavBadges();
            }
            case MESSAGE_HISTORY_RESULT -> {
                long conversationId = packet.getLong("conversationId");
                long beforeId = packet.getLong("beforeId");
                List<Message> history = packet.getList("messages", Message.class);
                if (currentConversation != null && currentConversation.id == conversationId) {
                    JScrollBar bar = messagesScroll.getVerticalScrollBar();
                    int oldMaximum = bar.getMaximum();
                    int oldValue = bar.getValue();
                    boolean initialPage = beforeId == 0;
                    session.setHistory(conversationId, history, initialPage);
                    if (!initialPage && history.size() < Constants.HISTORY_PAGE_SIZE) {
                        historyExhausted.add(conversationId);
                    }
                    if (history.isEmpty()) historyExhausted.add(conversationId);
                    renderMessages(initialPage);
                    if (!initialPage) {
                        SwingUtilities.invokeLater(() -> bar.setValue(
                                Math.max(0, bar.getMaximum() - oldMaximum + oldValue)));
                    } else {
                        sendReadReceipt();
                    }
                }
                if (historyLoadingConversation == conversationId) historyLoadingConversation = 0;
            }
            case MESSAGE_UPDATED -> {
                long messageId = packet.getLong("messageId");
                if (packet.getBoolean("recalled")) session.recallMessage(messageId);
                if (currentConversation != null
                        && currentConversation.id == packet.getLong("conversationId")) {
                    renderMessages(false);
                }
                refreshConversationList();
            }
            case MESSAGE_DELETE -> {
                session.deleteMessage(packet.getLong("messageId"));
                if (currentConversation != null
                        && currentConversation.id == packet.getLong("conversationId")) {
                    renderMessages(false);
                }
            }
            case REACTION_UPDATED -> {
                session.updateReactions(packet.getLong("messageId"), packet.getLongListMap("reactions"));
                if (currentConversation != null
                        && currentConversation.id == packet.getLong("conversationId")) {
                    renderMessages(false);
                }
            }
            case READ_RECEIPT -> {
                long userId = packet.getLong("userId");
                if (session.getCurrentUser() == null || userId != session.getCurrentUser().id) {
                    User reader = new User(userId, "", packet.getString("userName", "Người dùng"));
                    reader.avatarPath = packet.getString("userAvatar");
                    session.addReadReceipt(packet.getLong("messageId"), reader);
                    if (currentConversation != null
                            && currentConversation.id == packet.getLong("conversationId")) {
                        renderMessages(false);
                    }
                }
            }
            case MESSAGE_DELIVERED -> {
                session.markDelivered(packet.getLong("messageId"), packet.getLong("userId"));
                if (currentConversation != null
                        && currentConversation.id == packet.getLong("conversationId")) {
                    renderMessages(false);
                }
            }
            case TYPING -> {
                session.setTyping(packet.getLong("conversationId"), packet.getLong("userId"),
                        packet.getString("userName"), packet.getBoolean("typing"));
                if (currentConversation != null
                        && currentConversation.id == packet.getLong("conversationId")) {
                    refreshHeaderStatus();
                }
            }
            case FRIEND_DATA -> {
                if (packet.has("friends") || packet.has("incoming") || packet.has("outgoing")) {
                    List<User> friends = packet.getList("friends", User.class);
                    List<FriendRequest> incoming = packet.getList("incoming", FriendRequest.class);
                    List<FriendRequest> outgoing = packet.getList("outgoing", FriendRequest.class);
                    session.setFriendData(friends, incoming, outgoing);
                }
                if (packet.has("message")) showToast(packet.getString("message"), false);
                refreshContacts();
                refreshActivity();
                refreshConversationList();
                refreshHeader();
            }
            case USER_SEARCH_RESULT -> {
                if (addFriendDialog != null && addFriendDialog.isDisplayable()) {
                    addFriendDialog.setResults(packet.getList("users", User.class));
                }
            }
            case USER_ONLINE_RESULT -> {
                session.setOnlineUsers(packet.getList("users", User.class));
                refreshActivity();
                refreshContacts();
            }
            case USER_STATUS_CHANGED -> {
                session.updateStatus(packet.getLong("userId"), packet.getString("status"),
                        packet.getString("lastSeen"));
                refreshConversationList();
                refreshContacts();
                refreshActivity();
                refreshHeader();
                refreshInfoDrawer();
            }
            case PROFILE_UPDATED -> {
                User user = packet.getObject("user", User.class);
                session.updateProfile(user);
                avatarHeader.refresh();
                refreshConversationList();
                refreshContacts();
                refreshActivity();
                refreshHeader();
                refreshInfoDrawer();
                refreshSettings();
                if (profileDialog != null && profileDialog.isDisplayable()) {
                    if (user != null && user.id == session.getCurrentUser().id) {
                        profileDialog.updateAvatar(user);
                        profileDialog.showMessage("Đã cập nhật hồ sơ", true);
                    }
                }
            }
            case GROUP_UPDATED -> {
                if (packet.getBoolean("removed")) {
                    long conversationId = packet.getLong("conversationId");
                    session.removeConversation(conversationId);
                    if (currentConversation != null && currentConversation.id == conversationId) {
                        currentConversation = null;
                        chatCards.show(chatHost, "empty");
                        infoVisible = false;
                        infoDrawer.setVisible(false);
                        setTitle(Constants.APP_NAME);
                    }
                    if (groupInfoDialog != null) {
                        groupInfoDialog.dispose();
                        groupInfoDialog = null;
                    }
                    refreshConversationList();
                    showToast(packet.getString("reason", "Bạn đã rời khỏi nhóm"), false);
                }
            }
            case ERROR -> {
                String message = packet.getString("message", "Đã xảy ra lỗi");
                showToast(message, true);
                if (createGroupDialog != null && createGroupDialog.isDisplayable()) {
                    createGroupDialog.showError(message);
                }
            }
            case KICKED -> {
                if (!loggedOut) {
                    loggedOut = true;
                    JOptionPane.showMessageDialog(this,
                            packet.getString("message", "Bạn đã bị ngắt kết nối"),
                            "Ngắt kết nối", JOptionPane.WARNING_MESSAGE);
                    client.close();
                    dispose();
                    SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
                }
            }
            default -> {
            }
        }
    }

    @Override
    public void onDisconnected(Throwable cause) {
        SwingUtilities.invokeLater(() -> handleDisconnected(cause));
    }

    @Override
    public void onDownloadComplete(long attachmentId, String transferId, File file, boolean saveToDownloads) {
        SwingUtilities.invokeLater(() -> {
            requestedDownloads.remove(attachmentId);
            failedDownloads.remove(attachmentId);
            if (saveToDownloads) {
                showToast("Đã lưu tệp vào " + file.getAbsolutePath(), false);
            }
            if (uploadStatus.getText().startsWith("Đang tải tệp")) uploadStatus.setText(" ");
            if (currentConversation != null) renderMessages(false);
        });
    }

    @Override
    public void onDownloadProgress(long attachmentId, long received, long total) {
        if (total <= 0) return;
        int percent = (int) (received * 100 / total);
        SwingUtilities.invokeLater(() -> {
            if (uploadStatus.getText() == null || uploadStatus.getText().isBlank()
                    || uploadStatus.getText().contains("Đang tải")) {
                uploadStatus.setForeground(UiTheme.muted());
                uploadStatus.setText("Đang tải tệp • " + percent + "%");
            }
        });
    }

    private class BubbleActions implements ChatBubblePanel.Actions {
        @Override
        public void reply(Message message) {
            setReply(message);
        }

        @Override
        public void react(Message message, String reaction) {
            client.send(Packet.of(PacketType.REACTION_SET)
                    .put("messageId", message.id).put("reactionType", reaction));
        }

        @Override
        public void recall(Message message) {
            int result = JOptionPane.showConfirmDialog(MainChatFrame.this,
                    "Thu hồi tin nhắn này với mọi người?", "Thu hồi tin nhắn",
                    JOptionPane.YES_NO_OPTION);
            if (result == JOptionPane.YES_OPTION) {
                client.send(Packet.of(PacketType.MESSAGE_RECALL).put("messageId", message.id));
            }
        }

        @Override
        public void delete(Message message) {
            int result = JOptionPane.showConfirmDialog(MainChatFrame.this,
                    "Xóa tin nhắn này ở phía bạn? Người khác vẫn có thể nhìn thấy.",
                    "Xóa tin nhắn", JOptionPane.YES_NO_OPTION);
            if (result == JOptionPane.YES_OPTION) {
                client.send(Packet.of(PacketType.MESSAGE_DELETE).put("messageId", message.id));
            }
        }

        @Override
        public void forward(Message message) {
            forwardMessage(message);
        }

        @Override
        public void download(Message message, Attachment attachment, boolean saveToDownloads) {
            downloadAttachment(message, attachment, saveToDownloads);
        }

        @Override
        public void openImage(Message message, Attachment attachment, File file) {
            if (file == null) {
                downloadAttachment(message, attachment, false);
                return;
            }
            new ImageViewerDialog(MainChatFrame.this, attachment, file,
                    () -> downloadAttachment(message, attachment, true)).setVisible(true);
        }
    }

    private class NavItem extends JPanel {
        private final JLabel iconLabel = new JLabel();
        private final JLabel textLabel = new JLabel();
        private final Runnable action;
        private boolean active;
        private boolean danger;
        private int badge;

        NavItem(String icon, String text, Runnable action) {
            this.action = action;
            setOpaque(false);
            setBackground(UiTheme.sidebar());
            setLayout(new MigLayout("insets 6 2 6 2, fillx, wrap 1, alignx center", "[grow]", "[]1[]"));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFocusable(true);
            getInputMap(WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
            getInputMap(WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "open");
            getActionMap().put("open", new javax.swing.AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent event) { NavItem.this.action.run(); }
            });
            iconLabel.setIcon(new UiIcon(icon, 22));
            iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
            textLabel.setText(text);
            textLabel.setFont(new Font("SansSerif", Font.PLAIN, 9));
            textLabel.setHorizontalAlignment(SwingConstants.CENTER);
            add(iconLabel, "center");
            add(textLabel, "center");
            MouseAdapter listener = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    NavItem.this.action.run();
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    setBackground(UiTheme.hover());
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    setBackground(UiTheme.sidebar());
                    repaint();
                }
            };
            addMouseListener(listener);
            iconLabel.addMouseListener(listener);
            textLabel.addMouseListener(listener);
            setToolTipText(text);
            getAccessibleContext().setAccessibleName(text);
            setActive(false);
        }

        void setActive(boolean active) {
            this.active = active;
            iconLabel.setForeground(active ? UiTheme.accentText() : UiTheme.muted());
            textLabel.setForeground(active ? UiTheme.accentText() : UiTheme.muted());
            repaint();
        }

        void setDanger(boolean danger) {
            this.danger = danger;
            iconLabel.setForeground(danger ? UiTheme.errorText() : UiTheme.muted());
            textLabel.setForeground(danger ? UiTheme.errorText() : UiTheme.muted());
        }

        void setIcon(String icon) {
            iconLabel.setIcon(new UiIcon(icon, 22));
        }

        void setBadge(int count) {
            this.badge = count;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (active) {
                    g.setColor(UiTheme.selected());
                    g.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 12, 12);
                    g.setColor(UiTheme.ACCENT);
                    g.fillRoundRect(0, 10, 3, getHeight() - 20, 3, 3);
                } else if (getBackground() != null) {
                    g.setColor(getBackground());
                    g.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 12, 12);
                }
                if (isFocusOwner()) {
                    g.setColor(UiTheme.ACCENT);
                    g.setStroke(new java.awt.BasicStroke(2));
                    g.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 12, 12);
                }
                if (badge > 0) {
                    String text = badge > 9 ? "9+" : String.valueOf(badge);
                    g.setFont(new Font("SansSerif", Font.BOLD, 9));
                    int width = Math.max(16, g.getFontMetrics().stringWidth(text) + 8);
                    g.setColor(UiTheme.RED);
                    g.fillRoundRect(getWidth() - width - 3, 1, width, 16, 10, 10);
                    g.setColor(Color.WHITE);
                    g.drawString(text, getWidth() - width + 1, 12);
                }
            } finally {
                g.dispose();
            }
            super.paintComponent(graphics);
        }
    }

    private class AvatarHeader extends JPanel {
        AvatarHeader() {
            setOpaque(false);
            setLayout(new BorderLayout());
        }

        void refresh() {
            removeAll();
            User user = session.getCurrentUser();
            JLabel avatar = new JLabel(AvatarUtil.avatar(user, 42));
            add(avatar, BorderLayout.CENTER);
            revalidate();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(UiTheme.sidebar());
                g.fillOval(32, 31, 14, 14);
                g.setColor(UiTheme.GREEN);
                g.fillOval(34, 33, 10, 10);
            } finally {
                g.dispose();
            }
        }
    }
}
