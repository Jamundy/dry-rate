package com.dryrate.detectors;

import com.dryrate.DryRateManager;
import com.dryrate.RaidType;
import com.google.common.collect.ImmutableSet;
import java.util.HashSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.ObjectID;

/**
 * Theatre of Blood.
 *
 * The treasure room chests spawn as "parent" objects (TOB_TREASUREROOM_CHEST_LOC0-4) whose
 * visible variant shows whose chest it is and whether it holds a purple
 * (MINE/NOTMINE x STANDARD/RARE). The parent ID never changes, so the variant has to be resolved.
 */
@Slf4j
@Singleton
public class TobRaidDetector extends ChestRaidDetector
{
	private static final int TOB_REWARD_REGION = 12867; // same region RuneLite's Loot Tracker uses

	private static final Set<Integer> CHEST_PARENTS = ImmutableSet.of(
		ObjectID.TOB_TREASUREROOM_CHEST_LOC0,
		ObjectID.TOB_TREASUREROOM_CHEST_LOC1,
		ObjectID.TOB_TREASUREROOM_CHEST_LOC2,
		ObjectID.TOB_TREASUREROOM_CHEST_LOC3,
		ObjectID.TOB_TREASUREROOM_CHEST_LOC4
	);

	private final Set<Integer> chestsSeen = new HashSet<>();
	private boolean completionRecorded = false;

	@Inject
	public TobRaidDetector(Client client, DryRateManager dryRateManager)
	{
		super(client, dryRateManager);
	}

	@Override
	public RaidType getRaidType()
	{
		return RaidType.TOB;
	}

	@Override
	public int getRaidRegion()
	{
		return TOB_REWARD_REGION;
	}

	@Override
	protected void clearState()
	{
		chestsSeen.clear();
		completionRecorded = false;
	}

	@Override
	public boolean handleGameObjectSpawned(GameObjectSpawned event)
	{
		if (!isInRaid())
		{
			return false;
		}

		int objectId = event.getGameObject().getId();
		if (!CHEST_PARENTS.contains(objectId))
		{
			return false;
		}

		chestsSeen.add(objectId);
		// scene reloads respawn the chests; only the first sighting per visit is a completion
		if (!completionRecorded)
		{
			completionRecorded = true;
			log.debug("ToB completion: treasure room chest {} spawned", objectId);
			tracker.completion();
		}
		checkChests();
		return true;
	}

	@Override
	public void handleGameTick(GameTick event)
	{
		// chest variants depend on varbits that can arrive after the chests spawn
		if (isInRaid() && !tracker.isResolved())
		{
			checkChests();
		}
	}

	private void checkChests()
	{
		for (int parent : chestsSeen)
		{
			int variant = resolveVariant(parent);
			if (variant == ObjectID.TOB_TREASUREROOM_CHEST_MINE_RARE)
			{
				log.debug("ToB: own chest is purple");
				tracker.personalSignal();
				return;
			}
			if (variant == ObjectID.TOB_TREASUREROOM_CHEST_NOTMINE_RARE)
			{
				tracker.teamSignal();
			}
		}
	}
}
