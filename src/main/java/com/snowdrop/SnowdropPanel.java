package com.snowdrop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;

final class SnowdropPanel extends PluginPanel
{
    private final JPasswordField code=new JPasswordField();
    private final JPasswordField webhook=new JPasswordField();
    private final JTextArea status=words("Press Link account in Snowdrop CC’s #runelite channel to get your code and webhook. A clan rank is required.");
    SnowdropPanel(ConfigManager manager, SnowdropConfig config)
    {
        super(false); setLayout(new BorderLayout());setBackground(new Color(30,34,30));
        JPanel body=new JPanel();body.setBackground(getBackground());body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));body.setBorder(BorderFactory.createEmptyBorder(12,10,12,10));
        JLabel heading=new JLabel("Snowdrop CC",new ImageIcon(ImageUtil.resizeImage(ImageUtil.loadImageResource(getClass(),"/snowdrop.png"),48,48)),JLabel.LEFT);
        heading.setForeground(new Color(240,232,207));heading.setAlignmentX(Component.LEFT_ALIGNMENT);body.add(heading);body.add(Box.createVerticalStrut(8));
        body.add(words("For the Snowdrop clan chat (CC). Share your own drops, collection logs, combat achievements, pets, level-ups and completed quests with your clan."));
        body.add(Box.createVerticalStrut(14));
        for (String label:new String[]{"Private code","Private webhook"})
        {
            JPasswordField field=label.equals("Private code")?code:webhook;
            JLabel caption=new JLabel(label);caption.setForeground(Color.WHITE);caption.setAlignmentX(Component.LEFT_ALIGNMENT);body.add(caption);
            field.setAlignmentX(Component.LEFT_ALIGNMENT);field.setBackground(new Color(48,52,48));field.setForeground(Color.WHITE);field.setCaretColor(Color.WHITE);
            field.setMaximumSize(new Dimension(Integer.MAX_VALUE,28));body.add(field);body.add(Box.createVerticalStrut(8));
        }
        body.add(words("Sharing sends your RuneScape name and achievement details to Snowdrop's Discord. Discord also receives your IP address."));
        JButton save=new JButton("Save");
        JPanel actions=new JPanel(new GridLayout(1,1));actions.setOpaque(false);actions.setAlignmentX(Component.LEFT_ALIGNMENT);actions.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));actions.add(save);body.add(Box.createVerticalStrut(12));body.add(actions);
        save.addActionListener(e -> {
            try
            {
                String key=new String(code.getPassword()).trim(); String url=new String(webhook.getPassword()).trim();
                if (!key.matches("[A-Za-z0-9_-]{32,64}")) throw new IllegalArgumentException("Paste your private code from the Discord Link account button.");
                WebhookSender.validateUrl(url);
                if (JOptionPane.showConfirmDialog(this,
                    "Automatically share your RuneScape name, loot and achievements with Snowdrop CC?\n\n"
                    + "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers\n\n"
                    + "Disable Snowdrop in RuneLite to stop sharing.", "Connect to Snowdrop CC", JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
                ConnectionConsent.save(manager,key,url);
                status("Connected. Your achievements will be shared automatically.");
            } catch (IllegalArgumentException ex) { status(ex.getMessage()); }
        });
        body.add(Box.createVerticalStrut(12));body.add(status);
        body.add(Box.createVerticalStrut(12));body.add(words("You can hide this tab in Snowdrop’s plugin settings. Sharing continues while it is hidden.\n\nKeep RuneLite’s Loot Tracker enabled for drops. Link each of your characters in Discord; they share the same code and webhook.\n\nFor real collection logs, enable new-item notifications in OSRS settings. Disable repeat combat task notifications."));
        code.setText(config.code());webhook.setText(config.webhook());add(body,BorderLayout.NORTH);
    }
    private static JTextArea words(String text)
    {
        JTextArea area=new JTextArea(text);area.setColumns(22);area.setRows(Math.max(2,(text.length()+25)/26+text.split("\n",-1).length-1));
        area.setAlignmentX(Component.LEFT_ALIGNMENT);area.setLineWrap(true);area.setWrapStyleWord(true);area.setEditable(false);area.setOpaque(false);area.setForeground(new Color(210,215,205));
        area.setMaximumSize(new Dimension(Integer.MAX_VALUE,area.getPreferredSize().height));return area;
    }
    void status(String text) { SwingUtilities.invokeLater(() -> status.setText(text)); }
}
