package com.dryrate.detectors;

import com.dryrate.DryRateManager;
import com.dryrate.RaidType;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;

/**
 * Chambers of Xeric.
 *
 * After Olm dies a loot beam spawns and RAIDS_CLIENT_REWARDINDICATOR is set
 * (1 = standard, 2 = unique, 3 = dust, 4 = kit). The purple light shows for everyone in the team,
 * so whether the purple is the player's own is decided by their reward chest.
 */
@Slf4j
@Singleton
public class CoxRaidDetector extends ChestRaidDetector
{
	private static final int COX_REWARD_REGION = 12889;
	private static final int INDICATOR_UNIQUE = 2;

	private boolean lootBeamSeen = false;
	private boolean completionRecorded = false;

	@Inject
	public CoxRaidDetector(Client client, DryRateManager dryRateManager)
	{
		super(client, dryRateManager);
	}

	@Override
	public RaidType getRaidType()
	{
		return RaidType.COX;
	}

	@Override
	public int getRaidRegion()
	{
		return COX_REWARD_REGION;
	}

	@Override
	protected void clearState()
	{
		lootBeamSeen = false;
		completionRecorded = false;
	}

	@Override
	public boolean handleGameObjectSpawned(GameObjectSpawned event)
	{
		if (!isInRaid() || event.getGameObject().getId() != ObjectID.RAIDS_REWARD_LOOTBEAM)
		{
			return false;
		}

		lootBeamSeen = true;
		checkIndicator();
		return true;
	}

	@Override
	public void handleGameTick(GameTick event)
	{
		// the beam can spawn before the indicator varbit is set
		if (isInRaid() && lootBeamSeen && !completionRecorded)
		{
			checkIndicator();
		}
	}

	private void checkIndicator()
	{
		if (completionRecorded)
		{
			return;
		}

		int indicator = client.getVarbitValue(VarbitID.RAIDS_CLIENT_REWARDINDICATOR);
		if (indicator <= 0)
		{
			return;
		}

		completionRecorded = true;
		log.debug("CoX completion: reward indicator {}", indicator);
		tracker.completion();
		if (indicator == INDICATOR_UNIQUE)
		{
			tracker.teamSignal();
		}
	}
}
