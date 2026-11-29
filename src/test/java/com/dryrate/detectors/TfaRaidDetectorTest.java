package com.dryrate.detectors;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import net.runelite.api.Item;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class TfaRaidDetectorTest
{
	@Test
	public void detectsUniqueInChest()
	{
		Item[] items = {
			new Item(ItemID.COINS, 50000),
			new Item(ItemID.RONDACHE, 1),
		};
		assertTrue(TfaRaidDetector.containsUnique(items));
	}

	@Test
	public void ignoresRegularLootAndPet()
	{
		Item[] items = {
			new Item(ItemID.COINS, 50000),
			new Item(ItemID.ASCENSION_SHARDS, 3),
			new Item(ItemID.OCELLUSPET, 1),
			null,
		};
		assertFalse(TfaRaidDetector.containsUnique(items));
		assertFalse(TfaRaidDetector.containsUnique(null));
	}
}
