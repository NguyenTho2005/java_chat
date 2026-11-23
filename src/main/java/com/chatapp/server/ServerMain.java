package com.chatapp.server;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.server.ui.ServerMonitorFrame;

import javax.swing.SwingUtilities;

public final class ServerMain {
    public static void main(String[] args) {
        System.setProperty("flatlaf.useWindowDecorations", "true");
        UiTheme.install();
        SwingUtilities.invokeLater(() -> new ServerMonitorFrame().setVisible(true));
    }
}
