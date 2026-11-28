package com.clansound;

import com.google.inject.Provides;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.client.audio.AudioPlayer;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Clan Sound",
	description = "Plays custom sounds when clan chat messages and clan announcements arrive",
	tags = {"clan", "sound", "audio", "notification", "announcement"},
	internalName = "clan-sound"
)
public class ClanSoundPlugin extends Plugin
{
	@Inject
	private ClanSoundConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private Client client;

	@Inject
	private AudioPlayer audioPlayer;

	@Inject
	private ScheduledExecutorService executor;

	private ClanSoundPanel panel;
	private NavigationButton navButton;
	private long lastPlayedMillis;

	@Override
	protected void startUp()
	{
		panel = new ClanSoundPanel(this::chooseSound, this::testSound, this::resetSound, this::saveVolume);
		panel.setVolume(config.volume());

		navButton = NavigationButton.builder()
			.tooltip("Clan Sound")
			.icon(ImageUtil.loadImageResource(ClanSoundPlugin.class, "/sidebar_icon.png"))
			.priority(10)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);

		executor.execute(this::refreshStatus);
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navButton);
		navButton = null;
		panel = null;
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		SoundType sound = soundFor(event);
		if (sound == null || onCooldown())
		{
			return;
		}

		// play() reads from disk, so keep it off the client thread
		executor.execute(() -> play(sound));
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!ClanSoundConfig.GROUP.equals(event.getGroup())
			|| !ClanSoundConfig.VOLUME_KEY.equals(event.getKey()))
		{
			return;
		}

		// keep the panel slider in step when the volume is changed in the config panel
		int volume = config.volume();
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.setVolume(volume);
			}
		});
	}

	private SoundType soundFor(ChatMessage event)
	{
		ChatMessageType type = event.getType();
		if (type == ChatMessageType.CLAN_CHAT || type == ChatMessageType.CLAN_GUEST_CHAT)
		{
			if (config.ignoreOwnMessages() && isOwnMessage(event))
			{
				return null;
			}
			return SoundType.CHAT;
		}

		if (config.announcements()
			&& (type == ChatMessageType.CLAN_MESSAGE || type == ChatMessageType.CLAN_GUEST_MESSAGE))
		{
			return SoundType.ANNOUNCEMENT;
		}

		return null;
	}

	private boolean isOwnMessage(ChatMessage event)
	{
		Player local = client.getLocalPlayer();
		if (local == null || local.getName() == null || event.getName() == null)
		{
			return false;
		}

		return Text.sanitize(event.getName())
			.equalsIgnoreCase(Text.sanitize(local.getName()));
	}

	private void saveVolume(int volume)
	{
		configManager.setConfiguration(ClanSoundConfig.GROUP, ClanSoundConfig.VOLUME_KEY, volume);
	}

	private void chooseSound(SoundType type)
	{
		List<Filepath> chosen = new Filepath.Chooser()
			.setDialogTitle("Choose a WAV sound file for: " + type.getLabel())
			.setAcceptsFiles()
			.addExtensionFilter("WAV audio", "wav")
			.showDialog(panel);

		if (chosen == null || chosen.isEmpty())
		{
			return;
		}

		Filepath source = chosen.get(0);
		executor.execute(() -> copySound(source, type));
	}

	private void testSound(SoundType type)
	{
		executor.execute(() ->
		{
			if (!play(type))
			{
				showError("The sound could not be played. If you chose your own file, "
					+ "try a standard WAV file.");
			}
		});
	}

	private void copySound(Filepath source, SoundType type)
	{
		try
		{
			Filepath dir = getPluginDirectory();
			dir.createDirectories();
			Filepath target = dir.joinSegment(type.getFileName());

			try (InputStream in = source.openInputStream();
				OutputStream out = target.openOutputStream())
			{
				in.transferTo(out);
			}
		}
		catch (IOException e)
		{
			log.warn("Could not save the sound file", e);
			showError("That file could not be saved.");
			return;
		}

		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.setCustomSound(type, true);
			}
		});

		if (!play(type))
		{
			showError("The file was saved but could not be played. "
				+ "Try a standard WAV file.");
		}
	}

	private void resetSound(SoundType type)
	{
		executor.execute(() ->
		{
			try
			{
				getPluginDirectory().joinSegment(type.getFileName()).deleteIfExists();
			}
			catch (IOException e)
			{
				log.warn("Could not remove the custom sound", e);
				showError("Your own sound could not be removed.");
				return;
			}

			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.setCustomSound(type, false);
				}
			});
		});
	}

	private void refreshStatus()
	{
		for (SoundType type : SoundType.values())
		{
			boolean custom;
			try
			{
				custom = getPluginDirectory().joinSegment(type.getFileName()).isFile();
			}
			catch (IOException e)
			{
				custom = false;
			}

			boolean found = custom;
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.setCustomSound(type, found);
				}
			});
		}
	}

	private boolean play(SoundType type)
	{
		try
		{
			float volume = config.volume() / 100f;
			if (volume <= 0f)
			{
				return true;
			}

			float gain = (float) (20.0 * Math.log10(volume));
			Filepath file = getPluginDirectory().joinSegment(type.getFileName());
			if (file.isFile())
			{
				audioPlayer.play(file, gain);
			}
			else
			{
				audioPlayer.play(ClanSoundPlugin.class, type.getDefaultResource(), gain);
			}
			return true;
		}
		catch (Exception e)
		{
			log.debug("Could not play the {} sound", type, e);
			return false;
		}
	}

	private boolean onCooldown()
	{
		int seconds = config.cooldownSeconds();
		if (seconds <= 0)
		{
			return false;
		}

		long now = System.currentTimeMillis();
		if (now - lastPlayedMillis < seconds * 1000L)
		{
			return true;
		}

		lastPlayedMillis = now;
		return false;
	}

	private void showError(String message)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.showError(message);
			}
		});
	}

	@Provides
	ClanSoundConfig provideConfig(ConfigManager manager)
	{
		return manager.getConfig(ClanSoundConfig.class);
	}
}
