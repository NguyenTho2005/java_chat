package com.chatapp.client.ui.auth;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.components.RoundedPanel;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class RegisterPanel extends JPanel {
    public interface Listener {
        void onRegister(String username, String displayName, String password);
    }

    private final JTextField usernameField = new JTextField();
    private final JTextField displayNameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JPasswordField confirmField = new JPasswordField();
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton registerButton = UiTheme.primaryButton("Tạo tài khoản");
    private final Listener listener;

    public RegisterPanel(Listener listener) {
        this.listener = listener;
        setOpaque(false);
        setLayout(new MigLayout("insets 0, fillx, wrap 1", "[grow,fill]", "[]10[]8[]8[]8[]14[]10[]"));

        JLabel title = new JLabel("Tạo tài khoản mới");
        title.setFont(new Font("SansSerif", Font.BOLD, 28));
        title.setForeground(UiTheme.text());
        add(title);

        JLabel subtitle = new JLabel("Chỉ mất vài giây để bắt đầu trò chuyện cùng bạn bè.");
        subtitle.setFont(UiTheme.FONT);
        subtitle.setForeground(UiTheme.muted());
        add(subtitle, "gapbottom 12");

        add(fieldLabel("Tên đăng nhập"));
        usernameField.setToolTipText("3-32 ký tự: chữ, số, dấu chấm hoặc gạch dưới");
        UiTheme.styleTextInput(usernameField);
        add(usernameField, "h 42!");

        add(fieldLabel("Tên hiển thị"));
        UiTheme.styleTextInput(displayNameField);
        add(displayNameField, "h 42!");

        add(fieldLabel("Mật khẩu"));
        UiTheme.styleTextInput(passwordField);
        add(passwordField, "h 42!");

        add(fieldLabel("Nhập lại mật khẩu"));
        UiTheme.styleTextInput(confirmField);
        add(confirmField, "h 42!");

        errorLabel.setForeground(UiTheme.errorText());
        errorLabel.setFont(UiTheme.FONT_SMALL);
        add(errorLabel, "growx");

        registerButton.addActionListener(e -> submit());
        add(registerButton, "growx, h 44!");
        confirmField.addActionListener(e -> submit());
    }

    private JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UiTheme.FONT_BOLD);
        label.setForeground(UiTheme.text());
        return label;
    }

    private void submit() {
        errorLabel.setText(" ");
        String username = usernameField.getText().trim();
        String displayName = displayNameField.getText().trim();
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());
        if (!username.matches("[a-zA-Z0-9_.]{3,32}")) {
            error("Tên đăng nhập phải từ 3-32 ký tự, chỉ gồm chữ, số, dấu chấm hoặc gạch dưới");
            return;
        }
        if (displayName.isBlank()) {
            error("Vui lòng nhập tên hiển thị");
            return;
        }
        if (password.length() < 6) {
            error("Mật khẩu phải có ít nhất 6 ký tự");
            return;
        }
        if (!password.equals(confirm)) {
            error("Mật khẩu nhập lại không khớp");
            return;
        }
        listener.onRegister(username, displayName, password);
    }

    public void setBusy(boolean busy) {
        registerButton.setEnabled(!busy);
        registerButton.setText(busy ? "Đang tạo tài khoản..." : "Tạo tài khoản");
    }

    public void showError(String message) {
        error(message);
        setBusy(false);
    }

    public void showSuccess(String message) {
        errorLabel.setForeground(UiTheme.successText());
        errorLabel.setText(message);
        setBusy(false);
    }

    public void prefill(String username) {
        usernameField.setText(username);
        passwordField.setText("");
        confirmField.setText("");
    }

    public void reset() {
        errorLabel.setForeground(UiTheme.errorText());
        errorLabel.setText(" ");
        setBusy(false);
    }

    private void error(String message) {
        errorLabel.setForeground(UiTheme.errorText());
        errorLabel.setText("<html>" + message + "</html>");
    }
}
