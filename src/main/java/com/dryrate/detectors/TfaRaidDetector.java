package com.dryrate.detectors;

import com.dryrate.DryRateManager;
import com.dryrate.RaidType;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.util.Text;

/**
 * The Fractured Archive detector.
 *
 * Unlike the other detectors this one does not depend on region IDs or object IDs.
 * It uses two signals that RuneLite core also relies on:
 *  - the "Your completed Fractured Archive count is" chat message marks a completion
 *  - the TFA reward chest interface/inventory tells us exactly what the player received
 *
 * A completion leaves a pending chest check open until the reward interface is opened,
 * so loot claimed later from the lobby Loot Wheelbarrow is still checked.
 */
@Slf4j
@Singleton
public class TfaRaidDetector
{
	private static final String COMPLETION_MESSAGE = "Your completed Fractured Archive count is";

	/**
	 * Items that count as a Fractured Archive unique ("purple").
	 * Both charged and uncharged/inert variants are included in case the chest variant changes.
	 * The pet (Orion) is intentionally excluded, matching how the other raids are tracked.
	 */
	static final Set<Integer> UNIQUE_ITEM_IDS = ImmutableSet.of(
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

	private static final int[] VAULT_CHEST_VARBITS = {
		VarbitID.TFA_VAULT_CHEST_0_STATE,
		VarbitID.TFA_VAULT_CHEST_1_STATE,
		VarbitID.TFA_VAULT_CHEST_2_STATE,
		VarbitID.TFA_VAULT_CHEST_3_STATE,
		VarbitID.TFA_VAULT_CHEST_4_STATE,
		VarbitID.TFA_VAULT_CHEST_5_STATE,
		VarbitID.TFA_VAULT_CHEST_6_STATE,
		VarbitID.TFA_VAULT_CHEST_7_STATE,
	};

	@Inject
	private Client client;

	@Inject
	private DryRateManager dryRateManager;

	private boolean pendingChestCheck = false;
	private RaidDetector.UIUpdateCallback uiUpdateCallback;

	public void setUIUpdateCallback(RaidDetector.UIUpdateCallback callback)
	{
		this.uiUpdateCallback = callback;
	}

	public void handleChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}

		String message = Text.removeTags(event.getMessage());
		if (!message.startsWith(COMPLETION_MESSAGE))
		{
			return;
		}

		log.debug("TFA completion detected: {}", message);
		logVaultState();

		dryRateManager.handleRaidCompletion(RaidType.TFA);
		pendingChestCheck = true;
		updateUI();
	}

	public void handleWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() != InterfaceID.TFA_CHESTS || !pendingChestCheck)
		{
			return;
		}

		ItemContainer container = client.getItemContainer(InventoryID.TFA_CHESTS);
		if (container == null)
		{
			log.debug("TFA chest interface opened but container was null");
			return;
		}

		pendingChestCheck = false;

		if (containsUnique(container.getItems()))
		{
			log.debug("TFA personal unique detected");
			dryRateManager.handleUniqueDropReceived(RaidType.TFA);
			updateUI();
		}
	}

	static boolean containsUnique(Item[] items)
	{
		if (items == null)
		{
			return false;
		}

		for (Item item : items)
		{
			if (item != null && UNIQUE_ITEM_IDS.contains(item.getId()))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * Teammate purples are not detected yet: the meaning of the TFA vault chest varbits
	 * has not been confirmed. Log them so the values can be mapped from real raids.
	 */
	private void logVaultState()
	{
		if (!log.isDebugEnabled())
		{
			return;
		}

		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < VAULT_CHEST_VARBITS.length; i++)
		{
			sb.append(i).append('=').append(client.getVarbitValue(VAULT_CHEST_VARBITS[i])).append(' ');
		}
		log.debug("TFA vault chests: {}own={} claimable={}", sb,
			client.getVarbitValue(VarbitID.TFA_VAULT_OWN_CHEST),
			client.getVarbitValue(VarbitID.TFA_HAS_CLAIMABLE_LOOT));
	}

	public void reset()
	{
		pendingChestCheck = false;
	}

	private void updateUI()
	{
		if (uiUpdateCallback != null)
		{
			uiUpdateCallback.updateUI();
		}
	}
}
