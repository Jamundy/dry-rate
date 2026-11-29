package com.dryrate.detectors;

import com.dryrate.DryRateManager;
import com.dryrate.RaidType;
import com.dryrate.RaidUniques;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.util.Text;

/**
 * The Fractured Archive.
 *
 * Doesn't depend on regions or objects. It uses signals RuneLite core also relies on:
 * <ul>
 * <li>the "Your completed Fractured Archive count is" message marks a completion</li>
 * <li>the TFA reward interface shows exactly what the player received</li>
 * <li>the "&lt;name&gt; found something special: &lt;item&gt;" broadcast shows who got a purple</li>
 * </ul>
 * A completion stays open until the reward interface is opened, so loot claimed later from the
 * lobby Loot Wheelbarrow is still checked.
 */
@Slf4j
@Singleton
public class TfaRaidDetector
{
	private static final String COMPLETION_MESSAGE = "Your completed Fractured Archive count is";
	private static final String SPECIAL_LOOT_MESSAGE = " found something special: ";
	// a teammate's purple broadcast can arrive just before the completion message
	private static final long BROADCAST_WINDOW_MS = 60_000;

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

	private final Client client;
	private final PurpleTracker tracker;
	private RaidDetector.UIUpdateCallback uiUpdateCallback;
	private long lastTeammatePurpleTime = 0;

	@Inject
	public TfaRaidDetector(Client client, DryRateManager dryRateManager)
	{
		this.client = client;
		this.tracker = new PurpleTracker(new PurpleTracker.Listener()
		{
			@Override
			public void onCompletion()
			{
				dryRateManager.handleRaidCompletion(RaidType.TFA);
				updateUI();
			}

			@Override
			public void onPersonalUnique()
			{
				dryRateManager.handleUniqueDropReceived(RaidType.TFA);
				updateUI();
			}

			@Override
			public void onTeamUnique()
			{
				dryRateManager.handleTeamUniqueDropReceived(RaidType.TFA);
				updateUI();
			}
		});
	}

	public void setUIUpdateCallback(RaidDetector.UIUpdateCallback callback)
	{
		this.uiUpdateCallback = callback;
	}

	public void handleChatMessage(ChatMessage event)
	{
		ChatMessageType type = event.getType();
		if (type != ChatMessageType.GAMEMESSAGE && type != ChatMessageType.SPAM
			&& type != ChatMessageType.FRIENDSCHATNOTIFICATION)
		{
			return;
		}

		String message = Text.removeTags(event.getMessage()).replace(' ', ' ');

		int special = message.indexOf(SPECIAL_LOOT_MESSAGE);
		if (special > 0)
		{
			handlePurpleBroadcast(message.substring(0, special), message.substring(special + SPECIAL_LOOT_MESSAGE.length()));
			return;
		}

		if (type == ChatMessageType.FRIENDSCHATNOTIFICATION || !message.startsWith(COMPLETION_MESSAGE))
		{
			return;
		}

		log.debug("TFA completion: {}", message);
		logVaultState();

		tracker.completion();
		if (System.currentTimeMillis() - lastTeammatePurpleTime <= BROADCAST_WINDOW_MS)
		{
			tracker.teamSignal();
		}
		lastTeammatePurpleTime = 0;
	}

	private void handlePurpleBroadcast(String receiver, String item)
	{
		if (!RaidUniques.isTfaUniqueName(item))
		{
			return; // another raid's purple
		}

		if (isLocalPlayer(receiver))
		{
			tracker.personalSignal();
		}
		else if (tracker.isActive())
		{
			tracker.teamSignal();
		}
		else
		{
			lastTeammatePurpleTime = System.currentTimeMillis();
		}
	}

	public void handleWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() != InterfaceID.TFA_CHESTS)
		{
			return;
		}

		ItemContainer container = client.getItemContainer(InventoryID.TFA_CHESTS);
		if (container == null)
		{
			log.debug("TFA reward interface opened but its container was null");
			return;
		}

		tracker.chestOpened(RaidUniques.containsUnique(RaidType.TFA, container.getItems()));
	}

	private boolean isLocalPlayer(String name)
	{
		Player local = client.getLocalPlayer();
		return local != null && local.getName() != null
			&& Text.toJagexName(local.getName()).equalsIgnoreCase(Text.toJagexName(name.trim()));
	}

	/**
	 * Logs the vault chest varbits on each completion so their meaning can be mapped from real raids.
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

	/**
	 * Plugin shutdown. A completion whose chest was never opened is finished
	 * (a teammate purple seen for it is reported).
	 */
	public void reset()
	{
		tracker.finish();
		lastTeammatePurpleTime = 0;
	}

	private void updateUI()
	{
		if (uiUpdateCallback != null)
		{
			uiUpdateCallback.updateUI();
		}
	}
}
