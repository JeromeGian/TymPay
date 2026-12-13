package ui;

import java.awt.Image;
import java.awt.Window;
import java.net.URL;

import javax.swing.ImageIcon;

/** Applies the application logo to Swing windows. */
public final class WindowIcon {
    private WindowIcon() { }

    public static void apply(Window window) {
        if (window == null) return;

        URL logoUrl = WindowIcon.class.getResource("/ui/logo.png");
        if (logoUrl == null) {
            // Also support IDE runs where src is the classpath root.
            logoUrl = WindowIcon.class.getResource("logo.png");
        }
        if (logoUrl != null) {
            Image image = new ImageIcon(logoUrl).getImage();
            window.setIconImage(image);
        }
    }
}
