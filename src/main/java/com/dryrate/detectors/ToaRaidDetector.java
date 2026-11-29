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
 * Tombs of Amascut.
 *
 * When a unique is rolled, Osmumten's sarcophagus glows purple and only the player who received
 * it can open it; that player gets the sarcophagus instead of a normal chest. The vault chests and
 * the sarcophagus spawn as "parent" objects whose visible variant has to be resolved:
 * <ul>
 * <li>sarcophagus CLOSED_RARE (or already OPEN) = someone got a purple; CLOSED = no purple</li>
 * <li>a chest showing MINE_STANDARD = the player has a normal chest, so the purple isn't theirs</li>
 * </ul>
 */
@Slf4j
@Singleton
public class ToaRaidDetector extends ChestRaidDetector
{
	private static final int TOA_REWARD_REGION = 14672;

	// wait for the vault varbits to arrive before deciding; give up (as a teammate's purple) after MAX
	private static final int SETTLE_TICKS = 3;
	private static final int MAX_WAIT_TICKS = 20;

	private static final Set<Integer> CHEST_PARENTS = ImmutableSet.of(
		ObjectID.TOA_VAULT_CHEST_LOC0,
		ObjectID.TOA_VAULT_CHEST_LOC1,
		ObjectID.TOA_VAULT_CHEST_LOC2,
		ObjectID.TOA_VAULT_CHEST_LOC3,
		ObjectID.TOA_VAULT_CHEST_LOC4,
		ObjectID.TOA_VAULT_CHEST_LOC5,
		ObjectID.TOA_VAULT_CHEST_LOC6,
		ObjectID.TOA_VAULT_CHEST_LOC7
	);

	// chest variants that show the vault state has loaded but the chest isn't the player's
	private static final Set<Integer> OTHER_CHEST_VARIANTS = ImmutableSet.of(
		ObjectID.TOA_VAULT_CHEST_NOTMINE_STANDARD,
		ObjectID.TOA_VAULT_CHEST_OPEN,
		ObjectID.TOA_VAULT_CHEST_OPEN02,
		ObjectID.TOA_VAULT_CHEST_OPEN03,
		ObjectID.TOA_VAULT_CHEST_EMPTY,
		ObjectID.TOA_VAULT_CHEST_EMPTY02,
		ObjectID.TOA_VAULT_CHEST_EMPTY03
	);

	private final Set<Integer> chestsSeen = new HashSet<>();
	private boolean sarcophagusSeen = false;
	private boolean completionRecorded = false;
	private boolean decided = false;
	private int ticksSinceCompletion = 0;

	@Inject
	public ToaRaidDetector(Client client, DryRateManager dryRateManager)
	{
		super(client, dryRateManager);
	}

	@Override
	public RaidType getRaidType()
	{
		return RaidType.TOA;
	}

	@Override
	public int getRaidRegion()
	{
		return TOA_REWARD_REGION;
	}

	@Override
	protected void clearState()
	{
		chestsSeen.clear();
		sarcophagusSeen = false;
		completionRecorded = false;
		decided = false;
		ticksSinceCompletion = 0;
	}

	@Override
	public boolean handleGameObjectSpawned(GameObjectSpawned event)
	{
		if (!isInRaid())
		{
			return false;
		}

		int objectId = event.getGameObject().getId();
		if (objectId == ObjectID.TOA_VAULT_SARCOPHAGUS_PARENT)
		{
			sarcophagusSeen = true;
		}
		else if (CHEST_PARENTS.contains(objectId))
		{
			chestsSeen.add(objectId);
		}
		else
		{
			return false;
		}

		// scene reloads respawn these; only the first sighting per visit is a completion
		if (!completionRecorded)
		{
			completionRecorded = true;
			log.debug("ToA completion: vault object {} spawned", objectId);
			tracker.completion();
		}
		return true;
	}

	@Override
	public void handleGameTick(GameTick event)
	{
		if (!isInRaid() || !tracker.isActive() || decided)
		{
			return;
		}

		ticksSinceCompletion++;
		evaluate();
	}

	private void evaluate()
	{
		int sarcophagus = sarcophagusSeen ? resolveVariant(ObjectID.TOA_VAULT_SARCOPHAGUS_PARENT) : -1;
		boolean purple = sarcophagus == ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED_RARE
			|| sarcophagus == ObjectID.TOA_VAULT_SARCOPHAGUS_OPEN;
		boolean noPurple = sarcophagus == ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED;

		boolean ownChest = false;
		boolean chestsLoaded = false;
		for (int parent : chestsSeen)
		{
			int variant = resolveVariant(parent);
			if (variant == ObjectID.TOA_VAULT_CHEST_MINE_STANDARD)
			{
				ownChest = true;
				chestsLoaded = true;
			}
			else if (OTHER_CHEST_VARIANTS.contains(variant))
			{
				chestsLoaded = true;
			}
		}

		if (ticksSinceCompletion < SETTLE_TICKS)
		{
			return;
		}

		if (noPurple)
		{
			decided = true;
		}
		else if (purple && ownChest)
		{
			log.debug("ToA: purple sarcophagus, player has a normal chest -> teammate's purple");
			decided = true;
			tracker.teamSignal();
		}
		else if (purple && chestsLoaded)
		{
			log.debug("ToA: purple sarcophagus, no normal chest for the player -> player's purple");
			decided = true;
			tracker.personalSignal();
		}
		else if (ticksSinceCompletion >= MAX_WAIT_TICKS)
		{
			log.debug("ToA: vault state unresolved after {} ticks (sarcophagus variant {})", ticksSinceCompletion, sarcophagus);
			decided = true;
			if (purple)
			{
				// can't tell whose it is; don't reset the player's own streak on a guess
				tracker.teamSignal();
			}
		}
	}
}
