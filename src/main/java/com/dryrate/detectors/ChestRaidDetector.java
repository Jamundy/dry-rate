package com.dryrate.detectors;

import com.dryrate.DryRateManager;
import com.dryrate.RaidUniques;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ObjectComposition;

/**
 * Shared logic for raids whose reward room is a fixed region (CoX, ToB, ToA).
 *
 * Subclasses detect the completion and report purple evidence to {@link #tracker}; the player's
 * own reward chest contents (see {@link #handleRewardChest(Item[])}) decide whether a purple was
 * theirs, and leaving the reward room finishes the completion.
 */
abstract class ChestRaidDetector implements RaidDetector
{
	protected final Client client;
	protected final DryRateManager dryRateManager;
	protected final PurpleTracker tracker;

	private UIUpdateCallback uiUpdateCallback;
	private boolean inRaid = false;

	ChestRaidDetector(Client client, DryRateManager dryRateManager)
	{
		this.client = client;
		this.dryRateManager = dryRateManager;
		this.tracker = new PurpleTracker(new PurpleTracker.Listener()
		{
			@Override
			public void onCompletion()
			{
				dryRateManager.handleRaidCompletion(getRaidType());
				updateUI();
			}

			@Override
			public void onPersonalUnique()
			{
				dryRateManager.handleUniqueDropReceived(getRaidType());
				updateUI();
			}

			@Override
			public void onTeamUnique()
			{
				dryRateManager.handleTeamUniqueDropReceived(getRaidType());
				updateUI();
			}
		});
	}

	/**
	 * Clear per-visit state. Called when entering or leaving the reward room.
	 */
	protected abstract void clearState();

	@Override
	public boolean isInRaid()
	{
		return inRaid;
	}

	@Override
	public void setUIUpdateCallback(UIUpdateCallback callback)
	{
		this.uiUpdateCallback = callback;
	}

	@Override
	public void updateRaidState(int currentRegion)
	{
		boolean wasInRaid = inRaid;
		inRaid = currentRegion == getRaidRegion();

		if (!wasInRaid && inRaid)
		{
			clearState();
		}
		else if (wasInRaid && !inRaid)
		{
			reset();
		}
	}

	@Override
	public void reset()
	{
		// leaving without opening the chest: a purple seen in the team counts as a teammate's
		tracker.finish();
		inRaid = false;
		clearState();
	}

	@Override
	public void handleRewardChest(Item[] items)
	{
		tracker.chestOpened(RaidUniques.containsUnique(getRaidType(), items));
	}

	/**
	 * Resolve a multiloc (an object whose appearance depends on game state) to the variant the
	 * player currently sees, the same way RuneLite core does.
	 *
	 * @return the variant's object ID, or -1 if it can't be resolved yet
	 */
	protected int resolveVariant(int objectId)
	{
		ObjectComposition composition = client.getObjectDefinition(objectId);
		if (composition == null)
		{
			return -1;
		}
		if (composition.getImpostorIds() == null)
		{
			return objectId;
		}
		ObjectComposition impostor = composition.getImpostor();
		return impostor == null ? -1 : impostor.getId();
	}

	private void updateUI()
	{
		if (uiUpdateCallback != null)
		{
			uiUpdateCallback.updateUI();
		}
	}
}
