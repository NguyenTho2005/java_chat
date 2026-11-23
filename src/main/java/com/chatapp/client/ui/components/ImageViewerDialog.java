package com.chatapp.client.ui.components;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.common.model.Attachment;
import com.chatapp.common.util.FileUtils;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.io.File;

public class ImageViewerDialog extends JDialog {
    private final BufferedImage image;
    private final ImageCanvas canvas;

    public ImageViewerDialog(Window owner, Attachment attachment, File file, Runnable downloadAction) {
        super(owner, "Xem ảnh", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(new Color(0x111317));
        BufferedImage loaded = null;
        try {
            loaded = ImageIO.read(file);
        } catch (Exception ignored) {
        }
        image = loaded;
        canvas = new ImageCanvas();
        add(canvas, BorderLayout.CENTER);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(0x1B1E23));
        header.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 12));
        JLabel title = new JLabel(attachment == null ? file.getName() : attachment.fileName);
        title.setForeground(Color.WHITE);
        title.setFont(UiTheme.FONT_BOLD);
        header.add(title, BorderLayout.WEST);
        JLabel hint = new JLabel("Lăn chuột để phóng to • Nhấn đôi để vừa khung");
        hint.setForeground(new Color(0xA8ADB7));
        hint.setFont(UiTheme.FONT_SMALL);
        header.add(hint, BorderLayout.CENTER);
        JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        if (attachment != null) {
            JButton download = UiTheme.primaryButton("Tải xuống");
            download.addActionListener(e -> downloadAction.run());
            actions.add(download);
        }
        JButton close = new JButton("Đóng");
        close.setForeground(Color.WHITE);
        close.setBackground(new Color(0x30343A));
        close.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        close.setFocusPainted(false);
        close.addActionListener(e -> dispose());
        actions.add(close);
        header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JLabel footer = new JLabel(image == null ? "Không thể đọc ảnh"
                : image.getWidth() + " × " + image.getHeight() + " px • " + FileUtils.formatSize(file.length()),
                SwingConstants.CENTER);
        footer.setForeground(new Color(0xB8BDC7));
        footer.setFont(UiTheme.FONT_SMALL);
        footer.setBorder(BorderFactory.createEmptyBorder(6, 0, 8, 0));
        footer.setBackground(new Color(0x1B1E23));
        footer.setOpaque(true);
        add(footer, BorderLayout.SOUTH);

        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        setSize(new Dimension(980, 720));
        setMinimumSize(new Dimension(640, 480));
        setLocationRelativeTo(owner);
    }

    private class ImageCanvas extends JPanel {
        private double zoom = 1.0;
        private boolean fit = true;

        ImageCanvas() {
            setBackground(new Color(0x111317));
            addMouseWheelListener(this::zoom);
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        fit = true;
                        zoom = 1.0;
                        repaint();
                    }
                }
            });
        }

        private void zoom(MouseWheelEvent event) {
            fit = false;
            zoom *= event.getWheelRotation() < 0 ? 1.12 : 0.89;
            zoom = Math.max(0.1, Math.min(8.0, zoom));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (image == null) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double scale = Math.min(getWidth() / (double) image.getWidth(), getHeight() / (double) image.getHeight());
                scale = fit ? Math.min(1.0, scale) : scale * zoom;
                int w = (int) (image.getWidth() * scale);
                int h = (int) (image.getHeight() * scale);
                g.drawImage(image, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
            } finally {
                g.dispose();
            }
        }
    }
}
