package com.dryrate;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Item;
import net.runelite.api.gameval.ItemID;

/**
 * The items that count as a "purple" (unique) for each raid.
 *
 * Pets, Metamorphic dust, ornament kits and other cosmetics are deliberately not included:
 * they don't end a dry streak.
 */
public final class RaidUniques
{
	private RaidUniques()
	{
	}

	private static final Set<Integer> COX = ImmutableSet.of(
		ItemID.RAIDS_PRAYERSCROLL, // Dexterous prayer scroll
		ItemID.RAIDS_PRAYERSCROLL_AUGURY, // Arcane prayer scroll
		ItemID.TWISTED_BUCKLER,
		ItemID.DRAGONHUNTER_XBOW,
		ItemID.DINHS_BULWARK,
		ItemID.ANCESTRAL_HAT,
		ItemID.ANCESTRAL_ROBE_TOP,
		ItemID.ANCESTRAL_ROBE_BOTTOM,
		ItemID.DRAGON_CLAWS,
		ItemID.ELDER_MAUL,
		ItemID.KODAI_INSIGNIA,
		ItemID.TWISTED_BOW
	);

	private static final Set<Integer> TOB = ImmutableSet.of(
		ItemID.INFERNAL_DEFENDER_HILT, // Avernic defender hilt
		ItemID.GHRAZI_RAPIER,
		ItemID.SANGUINESTI_STAFF_UNCHARGED,
		ItemID.JUSTICIAR_FACEGUARD,
		ItemID.JUSTICIAR_CHESTGUARD,
		ItemID.JUSTICIAR_LEG_GUARDS,
		ItemID.SCYTHE_OF_VITUR_UNCHARGED
	);

	private static final Set<Integer> TOA = ImmutableSet.of(
		ItemID.OSMUMTENS_FANG,
		ItemID.LIGHTBEARER,
		ItemID.ELIDINIS_WARD,
		ItemID.MASORI_MASK,
		ItemID.MASORI_BODY,
		ItemID.MASORI_CHAPS,
		ItemID.TUMEKENS_SHADOW,
		ItemID.TUMEKENS_SHADOW_UNCHARGED
	);

	// Charged and uncharged/inert variants are both listed in case the chest variant changes.
	private static final Set<Integer> TFA = ImmutableSet.of(
		ItemID.ARCHIVISTS_FOLIO,
		ItemID.ARCHIVISTS_FOLIO_EMPTY,
		ItemID.TFA_ZEAL_REWARD, // Horn of Bran
		ItemID.ZORYAS_TOME,
		ItemID.ZORYAS_TOME_UNCHARGED,
		ItemID.RONDACHE,
		ItemID.ASCENSION_CROSSBOWS,
		ItemID.OBLIGATOR,
		ItemID.OBLIGATOR_UNCHARGED
	);

	private static final Map<RaidType, Set<Integer>> BY_RAID = ImmutableMap.of(
		RaidType.COX, COX,
		RaidType.TOB, TOB,
		RaidType.TOA, TOA,
		RaidType.TFA, TFA
	);

	/**
	 * Base names of the Fractured Archive uniques, as they appear in the purple broadcast.
	 */
	private static final Set<String> TFA_NAMES = ImmutableSet.of(
		"archivist's folio",
		"horn of bran",
		"zorya's tome",
		"rondache",
		"ascension crossbows",
		"obligator"
	);

	public static boolean isUnique(RaidType raid, int itemId)
	{
		Set<Integer> ids = BY_RAID.get(raid);
		return ids != null && ids.contains(itemId);
	}

	public static boolean containsUnique(RaidType raid, Item[] items)
	{
		if (items == null)
		{
			return false;
		}

		for (Item item : items)
		{
			if (item != null && isUnique(raid, item.getId()))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * @param itemName an item name such as "Zorya's tome (uncharged)"
	 */
	public static boolean isTfaUniqueName(String itemName)
	{
		if (itemName == null)
		{
			return false;
		}

		String name = itemName.trim().toLowerCase();
		for (String base : TFA_NAMES)
		{
			if (name.startsWith(base))
			{
				return true;
			}
		}
		return false;
	}
}
