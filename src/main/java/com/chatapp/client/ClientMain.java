package com.chatapp.client;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.client.ui.auth.LoginFrame;

import javax.swing.SwingUtilities;

public final class ClientMain {
    public static void main(String[] args) {
        System.setProperty("flatlaf.useWindowDecorations", "true");
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        UiTheme.install();
        SwingUtilities.invokeLater(() -> {
            LoginFrame frame = new LoginFrame();
            frame.setVisible(true);
        });
    }
}
