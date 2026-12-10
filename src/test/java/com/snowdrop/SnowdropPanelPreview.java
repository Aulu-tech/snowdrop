package com.snowdrop;

import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigManager;
import static org.mockito.Mockito.mock;

public final class SnowdropPanelPreview
{
    private static void layout(Container parent)
    {
        parent.doLayout();for (Component child:parent.getComponents()) if (child instanceof Container) layout((Container)child);
    }
    public static void main(String[] args) throws Exception
    {
        SwingUtilities.invokeAndWait(() -> {
            try
            {
                SnowdropPanel panel=new SnowdropPanel(mock(ConfigManager.class),new SnowdropConfig(){});
                panel.setSize(300,820);layout(panel);
                BufferedImage image=new BufferedImage(300,820,BufferedImage.TYPE_INT_RGB);
                java.awt.Graphics2D graphics=image.createGraphics();panel.printAll(graphics);graphics.dispose();
                File target=new File("build/preview.png");target.getParentFile().mkdirs();ImageIO.write(image,"png",target);
            } catch (Exception ex) { throw new RuntimeException(ex); }
        });
    }
}
