package com.dryrate.detectors;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.dryrate.RaidType;
import com.dryrate.RaidUniques;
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
		assertTrue(RaidUniques.containsUnique(RaidType.TFA, items));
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
		assertFalse(RaidUniques.containsUnique(RaidType.TFA, items));
		assertFalse(RaidUniques.containsUnique(RaidType.TFA, null));
	}

	@Test
	public void uniquesAreCheckedPerRaid()
	{
		Item[] tbow = {new Item(ItemID.TWISTED_BOW, 1)};
		assertTrue(RaidUniques.containsUnique(RaidType.COX, tbow));
		assertFalse(RaidUniques.containsUnique(RaidType.TOB, tbow));

		assertTrue(RaidUniques.containsUnique(RaidType.TOB, new Item[]{new Item(ItemID.SCYTHE_OF_VITUR_UNCHARGED, 1)}));
		assertTrue(RaidUniques.containsUnique(RaidType.TOA, new Item[]{new Item(ItemID.TUMEKENS_SHADOW_UNCHARGED, 1)}));
		// pets, dust and kits aren't purples
		assertFalse(RaidUniques.containsUnique(RaidType.COX, new Item[]{new Item(ItemID.OLMPET, 1)}));
		assertFalse(RaidUniques.containsUnique(RaidType.COX, new Item[]{new Item(ItemID.RAIDS_CHALLENGE_MORPH, 1)}));
		assertFalse(RaidUniques.containsUnique(RaidType.TOA, new Item[]{new Item(ItemID.WARDENPET_TUMEKEN, 1)}));
	}

	@Test
	public void matchesTfaBroadcastNames()
	{
		assertTrue(RaidUniques.isTfaUniqueName("Zorya's tome (uncharged)"));
		assertTrue(RaidUniques.isTfaUniqueName("Archivist's folio (inert)"));
		assertTrue(RaidUniques.isTfaUniqueName(" Rondache"));
		assertFalse(RaidUniques.isTfaUniqueName("Ascension shards"));
		assertFalse(RaidUniques.isTfaUniqueName("Twisted bow"));
		assertFalse(RaidUniques.isTfaUniqueName(null));
	}
}
