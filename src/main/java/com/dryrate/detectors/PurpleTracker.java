package com.dryrate.detectors;

/**
 * Decides, for one raid completion, whether a purple was the player's own or a teammate's.
 *
 * This class has no RuneLite dependencies so it can be unit tested; the raid detectors translate
 * game events into calls on it:
 * <ol>
 * <li>{@link #completion()} once per raid,</li>
 * <li>any number of {@link #personalSignal()} / {@link #teamSignal()} as evidence comes in,</li>
 * <li>{@link #chestOpened(boolean)} when the player's reward interface opens, and/or
 * {@link #finish()} when the player leaves the reward room.</li>
 * </ol>
 * Each completion reports at most one unique outcome. A purple is only reported as a teammate's
 * once it's clear it isn't the player's own (their chest held no unique, or they left).
 */
public final class PurpleTracker
{
	public interface Listener
	{
		void onCompletion();

		void onPersonalUnique();

		void onTeamUnique();
	}

	private final Listener listener;
	private boolean active;
	private boolean resolved;
	private boolean teamSeen;

	public PurpleTracker(Listener listener)
	{
		this.listener = listener;
	}

	/**
	 * A raid was completed. Any unfinished previous completion is finished first.
	 */
	public void completion()
	{
		finish();
		active = true;
		resolved = false;
		teamSeen = false;
		listener.onCompletion();
	}

	public boolean isActive()
	{
		return active;
	}

	/**
	 * @return true once this completion's unique outcome is decided (or there is no active completion)
	 */
	public boolean isResolved()
	{
		return !active || resolved;
	}

	/**
	 * Evidence that the player received the purple.
	 */
	public void personalSignal()
	{
		if (!active || resolved)
		{
			return;
		}
		resolved = true;
		listener.onPersonalUnique();
	}

	/**
	 * Evidence that someone in the team received a purple (possibly the player).
	 */
	public void teamSignal()
	{
		if (active && !resolved)
		{
			teamSeen = true;
		}
	}

	/**
	 * The player's reward interface opened.
	 *
	 * @param hasUnique whether it contained a unique for this raid
	 */
	public void chestOpened(boolean hasUnique)
	{
		if (!active || resolved)
		{
			return;
		}

		if (hasUnique)
		{
			personalSignal();
		}
		else
		{
			finish();
		}
	}

	/**
	 * No more evidence is coming (chest opened without a unique, or the player left).
	 * A purple seen in the team that wasn't the player's is reported as a teammate's.
	 */
	public void finish()
	{
		if (!active)
		{
			return;
		}

		if (!resolved && teamSeen)
		{
			listener.onTeamUnique();
		}
		active = false;
		resolved = true;
	}
}
