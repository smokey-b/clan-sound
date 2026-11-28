package com.clansound;

public enum SoundType
{
	CHAT("Chat messages", "custom.wav", "/default_sound.wav"),
	ANNOUNCEMENT("Announcements", "announcement.wav", "/default_announcement.wav");

	private final String label;
	private final String fileName;
	private final String defaultResource;

	SoundType(String label, String fileName, String defaultResource)
	{
		this.label = label;
		this.fileName = fileName;
		this.defaultResource = defaultResource;
	}

	public String getLabel()
	{
		return label;
	}

	public String getFileName()
	{
		return fileName;
	}

	public String getDefaultResource()
	{
		return defaultResource;
	}
}
