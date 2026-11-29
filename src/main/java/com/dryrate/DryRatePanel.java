package com.dryrate;

import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.text.NumberFormat;

/**
 * Side panel showing one box per tracked raid.
 */
@Slf4j
public class DryRatePanel extends PluginPanel
{
	private static final Color NO_STREAK_COLOR = new Color(100, 200, 100);
	private static final Color STREAK_COLOR = new Color(255, 200, 100);
	private static final Color FULL_RESET_COLOR = new Color(150, 45, 45);

	private static final Font TITLE_FONT = new Font("SansSerif", Font.BOLD, 18);
	private static final Font RAID_FONT = new Font("SansSerif", Font.BOLD, 16);
	private static final Font STREAK_FONT = new Font("SansSerif", Font.BOLD, 14);
	private static final Font STATS_FONT = new Font("SansSerif", Font.PLAIN, 12);
	private static final Font BUTTON_FONT = new Font("SansSerif", Font.PLAIN, 11);
	private static final NumberFormat NUMBER = NumberFormat.getIntegerInstance();

	private final DryRateManager dryRateManager;
	private final DryRateConfig config;
	private final JPanel mainPanel = new JPanel();

	public DryRatePanel(DryRateManager dryRateManager, DryRateConfig config)
	{
		// we provide our own scroll pane, so don't let PluginPanel wrap us in a second one
		super(false);
		this.dryRateManager = dryRateManager;
		this.config = config;

		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setLayout(new BorderLayout());

		mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
		mainPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

		// keep the boxes at the top instead of stretching them over the full height
		JPanel north = new JPanel(new BorderLayout());
		north.setBackground(ColorScheme.DARK_GRAY_COLOR);
		north.add(mainPanel, BorderLayout.NORTH);

		JScrollPane scrollPane = new JScrollPane(north);
		scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
		scrollPane.setBorder(null);
		scrollPane.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
		scrollPane.getVerticalScrollBar().setUnitIncrement(16);
		add(scrollPane, BorderLayout.CENTER);

		updateDisplay();
	}

	public void updateDisplay()
	{
		SwingUtilities.invokeLater(this::rebuild);
	}

	/**
	 * Refresh after a config change (e.g. a raid's tracking was turned on or off)
	 */
	public void forceRefresh()
	{
		updateDisplay();
	}

	private void rebuild()
	{
		mainPanel.removeAll();

		JLabel titleLabel = new JLabel("Dry Rate Tracker");
		titleLabel.setForeground(Color.WHITE);
		titleLabel.setFont(TITLE_FONT);
		titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
		mainPanel.add(titleLabel);
		mainPanel.add(Box.createVerticalStrut(12));

		boolean anyShown = false;
		for (RaidType raidType : RaidType.values())
		{
			if (!isTracked(raidType))
			{
				continue;
			}
			mainPanel.add(createRaidBox(raidType));
			mainPanel.add(Box.createVerticalStrut(8));
			anyShown = true;
		}

		if (!anyShown)
		{
			JLabel none = new JLabel("<html><center>No raids are being tracked.<br>Turn one on in the plugin settings.</center></html>");
			none.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			none.setFont(STATS_FONT);
			none.setAlignmentX(Component.CENTER_ALIGNMENT);
			mainPanel.add(none);
		}

		mainPanel.revalidate();
		mainPanel.repaint();
	}

	private boolean isTracked(RaidType raidType)
	{
		switch (raidType)
		{
			case COX:
				return config.trackCoX();
			case TOB:
				return config.trackToB();
			case TOA:
				return config.trackToA();
			case TFA:
				return config.trackTFA();
			default:
				return true;
		}
	}

	private JPanel createRaidBox(RaidType raidType)
	{
		DryRateData data = dryRateManager.getRaidData(raidType);

		JPanel box = new JPanel();
		box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
		box.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		box.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR, 1),
			new EmptyBorder(8, 10, 10, 10)
		));

		JLabel title = centered(raidType.getShortName(), RAID_FONT, Color.WHITE);
		title.setToolTipText(raidType.getFullName());
		box.add(title);
		box.add(Box.createVerticalStrut(4));

		int streak = data.getCurrentDryStreak();
		box.add(centered(streak == 0 ? "No dry streak" : "Current dry: " + NUMBER.format(streak),
			STREAK_FONT, streak == 0 ? NO_STREAK_COLOR : STREAK_COLOR));
		box.add(Box.createVerticalStrut(6));

		// label on the left, value on the right; stays inside the box for any number size
		JPanel stats = new JPanel(new GridLayout(0, 2, 0, 1));
		stats.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		stats.setAlignmentX(Component.CENTER_ALIGNMENT);
		double perPurple = data.getOverallAverageDryStreak();
		addStat(stats, "Completions", NUMBER.format(data.getTotalCompletions()));
		addStat(stats, "Uniques", NUMBER.format(data.getTotalUniques()));
		addStat(stats, "Longest dry", NUMBER.format(data.getLongestDryStreak()));
		addStat(stats, "Raids per purple", perPurple == 0.0 ? "-" : String.format("%.1f", perPurple));
		box.add(stats);
		box.add(Box.createVerticalStrut(8));

		JPanel buttons = new JPanel(new GridLayout(1, 2, 6, 0));
		buttons.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		buttons.setAlignmentX(Component.CENTER_ALIGNMENT);
		buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));

		JButton resetStreak = button("Reset streak", ColorScheme.DARKER_GRAY_HOVER_COLOR,
			"Set the current dry streak back to 0 (completions and uniques are kept)");
		resetStreak.addActionListener(e ->
		{
			if (confirmStreakReset("Reset the " + raidType.getShortName() + " dry streak to 0?"))
			{
				dryRateManager.resetDryStreak(raidType);
				updateDisplay();
			}
		});

		JButton resetAll = button("Reset all", FULL_RESET_COLOR,
			"Clear every " + raidType.getShortName() + " statistic");
		resetAll.addActionListener(e ->
		{
			int result = JOptionPane.showConfirmDialog(
				DryRatePanel.this,
				"Reset ALL data for " + raidType.getFullName() + "?\n" +
					"This clears the current and longest dry streak, completions and uniques.\n\n" +
					"This can't be undone.",
				"Confirm Full Reset",
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE
			);

			if (result == JOptionPane.YES_OPTION)
			{
				dryRateManager.resetAllData(raidType);
				updateDisplay();
			}
		});

		buttons.add(resetStreak);
		buttons.add(resetAll);
		box.add(buttons);

		return box;
	}

	private static void addStat(JPanel stats, String name, String value)
	{
		JLabel nameLabel = new JLabel(name);
		nameLabel.setFont(STATS_FONT);
		nameLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		JLabel valueLabel = new JLabel(value, JLabel.RIGHT);
		valueLabel.setFont(STATS_FONT);
		valueLabel.setForeground(Color.WHITE);

		stats.add(nameLabel);
		stats.add(valueLabel);
	}

	private static JLabel centered(String text, Font font, Color color)
	{
		JLabel label = new JLabel(text);
		label.setFont(font);
		label.setForeground(color);
		label.setAlignmentX(Component.CENTER_ALIGNMENT);
		return label;
	}

	private static JButton button(String text, Color background, String tooltip)
	{
		JButton button = new JButton(text);
		button.setFont(BUTTON_FONT);
		button.setBackground(background);
		button.setForeground(Color.WHITE);
		button.setFocusPainted(false);
		button.setToolTipText(tooltip);
		return button;
	}

	/**
	 * Streak resets follow the "Confirm resets" setting. Full resets always ask, since they can't be undone.
	 */
	private boolean confirmStreakReset(String question)
	{
		if (!config.resetConfirmation())
		{
			return true;
		}

		return JOptionPane.showConfirmDialog(DryRatePanel.this, question, "Confirm Reset", JOptionPane.YES_NO_OPTION)
			== JOptionPane.YES_OPTION;
	}
}
