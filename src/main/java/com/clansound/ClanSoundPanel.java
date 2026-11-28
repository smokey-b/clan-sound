package com.clansound;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.PluginPanel;

public class ClanSoundPanel extends PluginPanel
{
	private final JSlider volumeSlider = new JSlider(0, 100, 100);
	private final JLabel volumeLabel = new JLabel("Volume: 100%");
	private final Map<SoundType, JLabel> statusLabels = new EnumMap<>(SoundType.class);
	private boolean updatingVolume;

	public ClanSoundPanel(Consumer<SoundType> onChoose, Consumer<SoundType> onTest,
		Consumer<SoundType> onReset, IntConsumer onVolumeChanged)
	{
		super(false);
		setLayout(new BorderLayout());
		setBorder(new EmptyBorder(10, 10, 10, 10));

		JPanel content = new JPanel(new GridBagLayout());
		GridBagConstraints constraints = new GridBagConstraints();
		constraints.gridx = 0;
		constraints.gridy = 0;
		constraints.weightx = 1;
		constraints.fill = GridBagConstraints.HORIZONTAL;
		constraints.insets = new Insets(0, 0, 8, 0);

		// the slider only saves the volume when it is released, so dragging does not write the config on every step
		volumeSlider.addChangeListener(e ->
		{
			volumeLabel.setText("Volume: " + volumeSlider.getValue() + "%");
			if (!updatingVolume && !volumeSlider.getValueIsAdjusting())
			{
				onVolumeChanged.accept(volumeSlider.getValue());
			}
		});

		JPanel volumePanel = new JPanel(new GridLayout(0, 1, 0, 2));
		volumePanel.add(volumeLabel);
		volumePanel.add(volumeSlider);
		addRow(content, constraints, volumePanel);

		for (SoundType type : SoundType.values())
		{
			JLabel status = new JLabel();
			statusLabels.put(type, status);

			JButton choose = new JButton("Choose file (.wav)");
			choose.addActionListener(e -> onChoose.accept(type));

			JButton test = new JButton("Test sound");
			test.addActionListener(e -> onTest.accept(type));

			JButton reset = new JButton("Reset to default");
			reset.addActionListener(e -> onReset.accept(type));

			JPanel section = new JPanel(new GridLayout(0, 1, 0, 4));
			section.setBorder(BorderFactory.createTitledBorder(type.getLabel()));
			section.add(status);
			section.add(choose);
			section.add(test);
			section.add(reset);
			addRow(content, constraints, section);

			setCustomSound(type, false);
		}

		add(content, BorderLayout.NORTH);
	}

	public void setVolume(int volume)
	{
		updatingVolume = true;
		volumeSlider.setValue(volume);
		volumeLabel.setText("Volume: " + volume + "%");
		updatingVolume = false;
	}

	public void setCustomSound(SoundType type, boolean custom)
	{
		statusLabels.get(type).setText(custom ? "Using your own sound" : "Using the default sound");
	}

	public void showError(String message)
	{
		JOptionPane.showMessageDialog(this, message);
	}

	private static void addRow(JPanel content, GridBagConstraints constraints, JComponent component)
	{
		content.add(component, constraints);
		constraints.gridy++;
	}
}
