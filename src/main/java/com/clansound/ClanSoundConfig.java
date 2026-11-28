package com.clansound;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup(ClanSoundConfig.GROUP)
public interface ClanSoundConfig extends Config
{
	String GROUP = "clansound";
	String VOLUME_KEY = "volume";

	@Range(max = 100)
	@ConfigItem(
		keyName = VOLUME_KEY,
		name = "Volume",
		description = "Volume of the sounds, from 0 (muted) to 100 (full)",
		position = 1
	)
	default int volume()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "ignoreOwnMessages",
		name = "Ignore my own messages",
		description = "Do not play the sound for messages you send yourself",
		position = 2
	)
	default boolean ignoreOwnMessages()
	{
		return true;
	}

	@ConfigItem(
		keyName = "announcements",
		name = "Clan announcements",
		description = "Play the announcement sound for clan announcements (system messages in clan chat)",
		position = 3
	)
	default boolean announcements()
	{
		return false;
	}

	@Range(max = 60)
	@ConfigItem(
		keyName = "cooldownSeconds",
		name = "Cooldown (seconds)",
		description = "Minimum seconds between sounds, so they do not overlap. 0 means no cooldown",
		position = 4
	)
	default int cooldownSeconds()
	{
		return 0;
	}
}
