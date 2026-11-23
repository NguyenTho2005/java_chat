package com.chatapp.server.ui;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.components.RoundedPanel;
import com.chatapp.common.util.Constants;
import com.chatapp.server.core.ClientHandler;
import com.chatapp.server.core.TcpServer;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class ServerMonitorFrame extends JFrame {
    private final JTextField portField = new JTextField(String.valueOf(Constants.DEFAULT_PORT));
    private final JLabel ipValue = new JLabel();
    private final JButton startStopButton = UiTheme.primaryButton("Khởi động máy chủ");
    private final JLabel statusLabel = new JLabel("● Máy chủ đang dừng");
    private final MetricCard usersCard = new MetricCard("Tổng người dùng", "👤");
    private final MetricCard onlineCard = new MetricCard("Máy khách trực tuyến", "🟢");
    private final MetricCard groupsCard = new MetricCard("Nhóm hoạt động", "👥");
    private final MetricCard messagesCard = new MetricCard("Tin nhắn đã gửi", "💬");
    private final ClientTableModel tableModel = new ClientTableModel();
    private final JTable clientsTable = new JTable(tableModel);
    private final JTextPane logPane = new JTextPane();
    private final JComboBox<String> logFilter = new JComboBox<>(new String[]{"Tất cả", "INFO", "PACKET", "FILE", "ERROR"});
    private final List<TcpServer.LogEvent> logEvents = new ArrayList<>();
    private TcpServer server;
    private Timer metricsTimer;

    public ServerMonitorFrame() {
        super("ZaloChat • Bảng điều khiển máy chủ");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1040, 680));
        setSize(1180, 780);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UiTheme.canvas());
        setTitle("ZaloChat • Bảng điều khiển máy chủ");

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        clientsTable.setRowHeight(30);
        clientsTable.setFont(UiTheme.FONT_SMALL);
        clientsTable.getTableHeader().setFont(UiTheme.FONT_BOLD);
        clientsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        clientsTable.setFillsViewportHeight(true);
        DefaultTableCellRenderer center = new DefaultTableCellRenderer();
        center.setHorizontalAlignment(JLabel.CENTER);
        for (int i = 0; i < clientsTable.getColumnCount(); i++) {
            if (i != 2) clientsTable.getColumnModel().getColumn(i).setCellRenderer(center);
        }

        logPane.setEditable(false);
        logPane.setFont(new Font("Monospaced", Font.PLAIN, 12));
        logPane.setBackground(new Color(0x14171C));
        logPane.setForeground(new Color(0xD7DCE4));
        logPane.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        logFilter.addActionListener(e -> rebuildLog());
        startStopButton.addActionListener(e -> toggleServer());

        metricsTimer = new Timer(1000, e -> refreshMetrics());
        metricsTimer.start();
        refreshMetrics();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (server != null && server.isRunning()) {
                    int answer = JOptionPane.showConfirmDialog(ServerMonitorFrame.this,
                            "Máy chủ đang chạy. Dừng máy chủ và thoát?", "Thoát",
                            JOptionPane.YES_NO_OPTION);
                    if (answer != JOptionPane.YES_OPTION) return;
                    server.stop();
                }
                dispose();
                System.exit(0);
            }
        });
        try {
            InetAddress local = InetAddress.getLocalHost();
            ipValue.setText(local.getHostAddress());
        } catch (Exception e) {
            ipValue.setText("127.0.0.1");
        }
    }

    private JPanel buildTopBar() {
        JPanel top = new JPanel(new MigLayout("insets 14 18, fillx", "[grow][]14[]10[]10[]", "[]4[]"));
        top.setBackground(UiTheme.panel());
        top.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.border()));
        JLabel title = new JLabel("Bảng điều khiển máy chủ ZaloChat");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        title.setForeground(UiTheme.text());
        top.add(title, "split 2");
        JLabel subtitle = new JLabel("TCP thuần • Đóng khung theo độ dài • SQLite");
        subtitle.setFont(UiTheme.FONT_SMALL);
        subtitle.setForeground(UiTheme.muted());
        top.add(subtitle, "gapleft 12");
        JLabel ipLabel = new JLabel("IP:");
        ipLabel.setForeground(UiTheme.muted());
        top.add(ipLabel, "split 3, right");
        ipValue.setFont(UiTheme.FONT_BOLD);
        ipValue.setForeground(UiTheme.text());
        top.add(ipValue);
        JLabel portLabel = new JLabel("Cổng:");
        portLabel.setForeground(UiTheme.muted());
        top.add(portLabel, "split 2");
        UiTheme.styleTextInput(portField);
        portField.setPreferredSize(new Dimension(74, 34));
        top.add(portField, "w 74!, h 34!");
        top.add(startStopButton, "h 36!");
        statusLabel.setFont(UiTheme.FONT_SMALL);
        statusLabel.setForeground(UiTheme.muted());
        top.add(statusLabel, "span 5, left");
        return top;
    }

    private JPanel buildCenter() {
        JPanel center = new JPanel(new MigLayout("insets 14 16, fill, wrap 1", "[grow,fill]", "[]14[grow,fill]"));
        center.setOpaque(false);
        JPanel metrics = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]12[grow,fill]12[grow,fill]12[grow,fill]", "[]"));
        metrics.setOpaque(false);
        metrics.add(usersCard, "growx");
        metrics.add(onlineCard, "growx");
        metrics.add(groupsCard, "growx");
        metrics.add(messagesCard, "growx");
        center.add(metrics);

        JPanel content = new JPanel(new MigLayout("insets 0, fill", "[grow,fill]12[420!,fill]", "[grow,fill]"));
        content.setOpaque(false);
        RoundedPanel clientsCard = new RoundedPanel(UiTheme.panel());
        clientsCard.setBorderColor(UiTheme.border());
        clientsCard.setLayout(new BorderLayout());
        clientsCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JPanel clientsHeader = new JPanel(new MigLayout("insets 0, fillx", "[grow][]", "[]8[]"));
        clientsHeader.setOpaque(false);
        JLabel clientsTitle = new JLabel("Kết nối đang hoạt động");
        clientsTitle.setFont(UiTheme.FONT_TITLE.deriveFont(17f));
        clientsTitle.setForeground(UiTheme.text());
        clientsHeader.add(clientsTitle, "growx");
        JButton kick = new JButton("Ngắt kết nối");
        kick.setForeground(UiTheme.RED);
        kick.setFont(UiTheme.FONT_BOLD);
        kick.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        kick.setContentAreaFilled(false);
        kick.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        kick.addActionListener(e -> kickSelected());
        clientsHeader.add(kick);
        clientsCard.add(clientsHeader, BorderLayout.NORTH);
        JScrollPane clientsScroll = new JScrollPane(clientsTable);
        clientsScroll.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        clientsCard.add(clientsScroll, BorderLayout.CENTER);
        content.add(clientsCard, "grow");

        RoundedPanel logCard = new RoundedPanel(UiTheme.panel());
        logCard.setBorderColor(UiTheme.border());
        logCard.setLayout(new BorderLayout());
        logCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JPanel logHeader = new JPanel(new MigLayout("insets 0, fillx", "[grow][]", "[]"));
        logHeader.setOpaque(false);
        JLabel logTitle = new JLabel("Nhật ký mạng");
        logTitle.setFont(UiTheme.FONT_TITLE.deriveFont(17f));
        logTitle.setForeground(UiTheme.text());
        logHeader.add(logTitle, "growx");
        logFilter.setFont(UiTheme.FONT_SMALL);
        logHeader.add(logFilter);
        logCard.add(logHeader, BorderLayout.NORTH);
        JScrollPane logScroll = new JScrollPane(logPane);
        logScroll.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        logCard.add(logScroll, BorderLayout.CENTER);
        content.add(logCard, "grow");
        center.add(content, "grow");
        return center;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(UiTheme.sidebar());
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UiTheme.border()),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)));
        JLabel database = new JLabel("SQLite: " + Constants.databasePath()
                + " • Lưu trữ: " + Constants.serverStorage());
        database.setFont(UiTheme.FONT_SMALL);
        database.setForeground(UiTheme.muted());
        footer.add(database, BorderLayout.WEST);
        JLabel protocol = new JLabel("Khung: int32 độ dài | uint8 loại | payload");
        protocol.setFont(UiTheme.FONT_SMALL);
        protocol.setForeground(UiTheme.muted());
        footer.add(protocol, BorderLayout.EAST);
        return footer;
    }

    private void toggleServer() {
        if (server != null && server.isRunning()) {
            server.stop();
            server = null;
            startStopButton.setText("Khởi động máy chủ");
            UiTheme.stylePrimary(startStopButton);
            startStopButton.setBackground(UiTheme.ACCENT);
            startStopButton.setForeground(Color.WHITE);
            statusLabel.setText("● Máy chủ đang dừng");
            statusLabel.setForeground(UiTheme.muted());
            portField.setEnabled(true);
            refreshMetrics();
            return;
        }
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Cổng phải là số từ 1 đến 65535", "Cổng không hợp lệ",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        TcpServer newServer = new TcpServer(port);
        newServer.addLogListener(this::appendLog);
        try {
            newServer.start();
            server = newServer;
            startStopButton.setText("Dừng máy chủ");
            startStopButton.setBackground(UiTheme.RED);
            startStopButton.setForeground(Color.WHITE);
            statusLabel.setText("● Máy chủ đang chạy trên cổng " + port);
            statusLabel.setForeground(UiTheme.GREEN);
            portField.setEnabled(false);
            refreshMetrics();
        } catch (Exception e) {
            newServer.stop();
            JOptionPane.showMessageDialog(this, "Không thể khởi động máy chủ: " + e.getMessage(),
                    "Lỗi máy chủ", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void kickSelected() {
        int row = clientsTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Chọn một máy khách cần ngắt kết nối.",
                    "Chưa chọn máy khách", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        ClientHandler handler = tableModel.handlerAt(clientsTable.convertRowIndexToModel(row));
        if (handler != null && server != null) {
            server.kick(handler);
            refreshMetrics();
        }
    }

    private void refreshMetrics() {
        if (server == null) {
            usersCard.setValue("0");
            onlineCard.setValue("0");
            groupsCard.setValue("0");
            messagesCard.setValue("0");
            tableModel.setClients(List.of());
            return;
        }
        TcpServer.ServerStats stats = server.stats();
        usersCard.setValue(String.valueOf(stats.totalUsers()));
        onlineCard.setValue(String.valueOf(stats.onlineClients()));
        groupsCard.setValue(String.valueOf(stats.activeGroups()));
        messagesCard.setValue(String.valueOf(stats.totalMessages()));
        tableModel.setClients(server.clients());
    }

    private void appendLog(TcpServer.LogEvent event) {
        SwingUtilities.invokeLater(() -> {
            logEvents.add(event);
            if (logEvents.size() > 2000) logEvents.remove(0);
            String filter = (String) logFilter.getSelectedItem();
            if (filter == null || "Tất cả".equals(filter) || filter.equals(event.level())) {
                appendStyled(event);
            }
        });
    }

    private void appendStyled(TcpServer.LogEvent event) {
        StyledDocument document = logPane.getStyledDocument();
        SimpleAttributeSet attributes = new SimpleAttributeSet();
        Color color = switch (event.level()) {
            case "ERROR" -> new Color(0xFF6B6B);
            case "PACKET" -> new Color(0x66B3FF);
            case "FILE" -> new Color(0xC792EA);
            default -> new Color(0xB9C0CB);
        };
        StyleConstants.setForeground(attributes, color);
        StyleConstants.setFontFamily(attributes, "Monospaced");
        StyleConstants.setFontSize(attributes, 12);
        try {
            document.insertString(document.getLength(), event.formatted() + "\n", attributes);
            logPane.setCaretPosition(document.getLength());
        } catch (BadLocationException ignored) {
        }
    }

    private void rebuildLog() {
        logPane.setText("");
        String filter = (String) logFilter.getSelectedItem();
        for (TcpServer.LogEvent event : logEvents) {
            if (filter == null || "Tất cả".equals(filter) || filter.equals(event.level())) appendStyled(event);
        }
    }

    private static String duration(long connectedAt) {
        long seconds = Math.max(0, (System.currentTimeMillis() - connectedAt) / 1000);
        long minutes = seconds / 60;
        long hours = minutes / 60;
        if (hours > 0) return hours + "h " + (minutes % 60) + "m";
        return String.format("%02d:%02d", minutes, seconds % 60);
    }

    private static class MetricCard extends RoundedPanel {
        private final JLabel valueLabel = new JLabel("0");
        private final JLabel titleLabel;
        private final JLabel iconLabel;

        MetricCard(String title, String icon) {
            super(UiTheme.panel());
            setBorderColor(UiTheme.border());
            setLayout(new MigLayout("insets 14 16, fillx", "[]12[grow]", "[]4[]"));
            iconLabel = new JLabel(icon);
            iconLabel.setFont(new Font("SansSerif", Font.PLAIN, 24));
            add(iconLabel, "span 1 2, w 36!");
            titleLabel = new JLabel(title);
            titleLabel.setFont(UiTheme.FONT_SMALL);
            titleLabel.setForeground(UiTheme.muted());
            add(titleLabel, "growx");
            valueLabel.setFont(new Font("SansSerif", Font.BOLD, 26));
            valueLabel.setForeground(UiTheme.text());
            add(valueLabel, "growx");
        }

        void setValue(String value) {
            valueLabel.setText(value);
        }
    }

    private static class ClientTableModel extends AbstractTableModel {
        private final String[] columns = {"IP", "Cổng", "Tên đăng nhập", "Trạng thái", "Thời gian kết nối"};
        private List<ClientHandler> clients = List.of();

        void setClients(List<ClientHandler> clients) {
            this.clients = new ArrayList<>(clients);
            fireTableDataChanged();
        }

        ClientHandler handlerAt(int row) {
            return row >= 0 && row < clients.size() ? clients.get(row) : null;
        }

        @Override
        public int getRowCount() {
            return clients.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            ClientHandler client = clients.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> client.getIp();
                case 1 -> client.getPort();
                case 2 -> client.getUsername();
                case 3 -> client.isAuthenticated() ? client.getStatus() : "Chưa đăng nhập";
                case 4 -> duration(client.getConnectedAt());
                default -> "";
            };
        }
    }
}
