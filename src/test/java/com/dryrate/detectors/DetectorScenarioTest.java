package com.dryrate.detectors;

import static org.junit.Assert.assertEquals;
import com.dryrate.DryRateManager;
import com.dryrate.RaidType;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Before;
import org.junit.Test;

/**
 * Drives the real detectors through simulated raids with a fake client
 * (chest/sarcophagus variants, varbits and reward interfaces are set per test).
 */
public class DetectorScenarioTest
{
	/** multiloc parent -> variant currently shown (-1 = not resolvable yet) */
	private final Map<Integer, Integer> variants = new HashMap<>();
	private final Map<Integer, Integer> varbits = new HashMap<>();
	private final Map<Integer, Item[]> containers = new HashMap<>();
	private final java.util.List<String> recorded = new java.util.ArrayList<>();
	private DryRateManager manager;
	private Client client;

	/** Records what the detectors report instead of storing it. */
	private class RecordingManager extends DryRateManager
	{
		RecordingManager()
		{
			super(null, null, null, null);
		}

		@Override
		public void handleRaidCompletion(RaidType raidType)
		{
			recorded.add(raidType.name() + ":C");
		}

		@Override
		public void handleUniqueDropReceived(RaidType raidType)
		{
			recorded.add(raidType.name() + ":P");
		}

		@Override
		public void handleTeamUniqueDropReceived(RaidType raidType)
		{
			recorded.add(raidType.name() + ":T");
		}
	}

	/** An implementation of any interface where unlisted methods return default values. */
	@SuppressWarnings("unchecked")
	private static <T> T fake(Class<T> type, java.util.function.BiFunction<String, Object[], Object> impl)
	{
		return (T) java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
			Object result = impl.apply(method.getName(), args);
			if (result == null && method.getReturnType().isPrimitive())
			{
				Class<?> r = method.getReturnType();
				if (r == boolean.class) return false;
				if (r == void.class) return null;
				if (r == long.class) return 0L;
				if (r == double.class) return 0d;
				if (r == float.class) return 0f;
				return r == int.class ? (Object) 0 : (r == short.class ? (Object) (short) 0 : (r == byte.class ? (Object) (byte) 0 : (Object) (char) 0));
			}
			return result;
		});
	}

	private ObjectComposition definition(int id)
	{
		return fake(ObjectComposition.class, (m, a) -> {
			switch (m)
			{
				case "getId":
					return id;
				case "getImpostorIds":
					return variants.containsKey(id) ? new int[]{1} : null;
				case "getImpostor":
					int v = variants.get(id);
					return v < 0 ? null : definition(v);
				default:
					return null;
			}
		});
	}

	@Before
	public void setUp()
	{
		manager = new RecordingManager();
		Player local = fake(Player.class, (m, a) -> m.equals("getName") ? "Jamundy" : null);
		client = fake(Client.class, (m, a) -> {
			switch (m)
			{
				case "getObjectDefinition":
					return definition((int) a[0]);
				case "getVarbitValue":
					return varbits.getOrDefault((int) a[0], 0);
				case "getItemContainer":
					Item[] items = containers.get((int) a[0]);
					return items == null ? null : fake(ItemContainer.class, (m2, a2) -> m2.equals("getItems") ? items : null);
				case "getLocalPlayer":
					return local;
				default:
					return null;
			}
		});
	}

	private static GameObjectSpawned spawn(int id)
	{
		GameObjectSpawned e = new GameObjectSpawned();
		e.setGameObject(fake(GameObject.class, (m, a) -> m.equals("getId") ? id : null));
		return e;
	}

	private static void ticks(RaidDetector d, int n)
	{
		for (int i = 0; i < n; i++)
		{
			d.handleGameTick(new GameTick());
		}
	}

	private String events()
	{
		return String.join(",", recorded);
	}

	private static final Item[] COMMONS = {new Item(ItemID.COINS, 10_000)};

	// ---------------- ToB ----------------

	private TobRaidDetector tob()
	{
		TobRaidDetector d = new TobRaidDetector(client, manager);
		d.updateRaidState(12867);
		return d;
	}

	@Test
	public void tobDryRun()
	{
		TobRaidDetector d = tob();
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC0, ObjectID.TOB_TREASUREROOM_CHEST_MINE_STANDARD);
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC1, ObjectID.TOB_TREASUREROOM_CHEST_NOTMINE_STANDARD);
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC0));
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC1));
		ticks(d, 3);
		d.handleRewardChest(COMMONS);
		d.updateRaidState(1);
		assertEquals("TOB:C", events());
	}

	@Test
	public void tobOwnPurpleFromChestVariantEvenIfResolvedLate()
	{
		TobRaidDetector d = tob();
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC0, -1); // varbits not in yet
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC0));
		assertEquals("TOB:C", events());
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC0, ObjectID.TOB_TREASUREROOM_CHEST_MINE_RARE);
		ticks(d, 1);
		d.handleRewardChest(new Item[]{new Item(ItemID.SCYTHE_OF_VITUR_UNCHARGED, 1)});
		d.updateRaidState(1);
		assertEquals("TOB:C,TOB:P", events());
	}

	@Test
	public void tobTeammatePurple()
	{
		TobRaidDetector d = tob();
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC0, ObjectID.TOB_TREASUREROOM_CHEST_MINE_STANDARD);
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC2, ObjectID.TOB_TREASUREROOM_CHEST_NOTMINE_RARE);
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC0));
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC2));
		d.handleRewardChest(COMMONS);
		assertEquals("TOB:C,TOB:T", events());
	}

	@Test
	public void tobSceneReloadDoesNotDoubleCount()
	{
		TobRaidDetector d = tob();
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC0, ObjectID.TOB_TREASUREROOM_CHEST_MINE_STANDARD);
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC0));
		d.handleRewardChest(COMMONS);
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC0));
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC1));
		assertEquals("TOB:C", events());
	}

	@Test
	public void tobLeaveWithoutLootingTeammatePurple()
	{
		TobRaidDetector d = tob();
		variants.put(ObjectID.TOB_TREASUREROOM_CHEST_LOC1, ObjectID.TOB_TREASUREROOM_CHEST_NOTMINE_RARE);
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC1));
		d.updateRaidState(1);
		// next raid
		d.updateRaidState(12867);
		variants.clear();
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC0));
		assertEquals("TOB:C,TOB:T,TOB:C", events());
	}

	@Test
	public void tobIgnoresObjectsOutsideRewardRoom()
	{
		TobRaidDetector d = new TobRaidDetector(client, manager);
		d.updateRaidState(1);
		d.handleGameObjectSpawned(spawn(ObjectID.TOB_TREASUREROOM_CHEST_LOC0));
		d.handleRewardChest(COMMONS);
		assertEquals("", events());
	}

	// ---------------- ToA ----------------

	private ToaRaidDetector toa()
	{
		ToaRaidDetector d = new ToaRaidDetector(client, manager);
		d.updateRaidState(14672);
		return d;
	}

	private void toaVault(ToaRaidDetector d, int sarcophagus, int... chestVariants)
	{
		int[] parents = {ObjectID.TOA_VAULT_CHEST_LOC0, ObjectID.TOA_VAULT_CHEST_LOC1, ObjectID.TOA_VAULT_CHEST_LOC2};
		variants.put(ObjectID.TOA_VAULT_SARCOPHAGUS_PARENT, sarcophagus);
		d.handleGameObjectSpawned(spawn(ObjectID.TOA_VAULT_SARCOPHAGUS_PARENT));
		for (int i = 0; i < chestVariants.length; i++)
		{
			variants.put(parents[i], chestVariants[i]);
			d.handleGameObjectSpawned(spawn(parents[i]));
		}
	}

	@Test
	public void toaDryRun()
	{
		ToaRaidDetector d = toa();
		toaVault(d, ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED, ObjectID.TOA_VAULT_CHEST_MINE_STANDARD, ObjectID.TOA_VAULT_CHEST_NOTMINE_STANDARD);
		ticks(d, 5);
		d.handleRewardChest(COMMONS);
		d.updateRaidState(1);
		assertEquals("TOA:C", events());
	}

	@Test
	public void toaOwnPurpleFromSarcophagus()
	{
		ToaRaidDetector d = toa();
		toaVault(d, ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED_RARE, ObjectID.TOA_VAULT_CHEST_NOTMINE_STANDARD, ObjectID.TOA_VAULT_CHEST_NOTMINE_STANDARD);
		ticks(d, 2);
		assertEquals("waits for the vault to settle", "TOA:C", events());
		ticks(d, 1);
		d.updateRaidState(1);
		assertEquals("TOA:C,TOA:P", events());
	}

	@Test
	public void toaSoloPurple()
	{
		ToaRaidDetector d = toa();
		toaVault(d, ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED_RARE, ObjectID.TOA_VAULT_CHEST_EMPTY);
		ticks(d, 3);
		assertEquals("TOA:C,TOA:P", events());
	}

	@Test
	public void toaTeammatePurple()
	{
		ToaRaidDetector d = toa();
		toaVault(d, ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED_RARE, ObjectID.TOA_VAULT_CHEST_MINE_STANDARD, ObjectID.TOA_VAULT_CHEST_NOTMINE_STANDARD);
		ticks(d, 3);
		d.handleRewardChest(COMMONS);
		assertEquals("TOA:C,TOA:T", events());
	}

	@Test
	public void toaUnresolvedVaultIsNotCountedAsOwnPurple()
	{
		ToaRaidDetector d = toa();
		toaVault(d, ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED_RARE, -1, -1);
		ticks(d, 25);
		d.updateRaidState(1);
		assertEquals("TOA:C,TOA:T", events());
	}

	@Test
	public void toaRewardInterfaceWithUniqueCountsAsOwn()
	{
		ToaRaidDetector d = toa();
		toaVault(d, ObjectID.TOA_VAULT_SARCOPHAGUS_CLOSED_RARE, -1, -1);
		ticks(d, 1);
		d.handleRewardChest(new Item[]{new Item(ItemID.OSMUMTENS_FANG, 1)});
		ticks(d, 25);
		d.updateRaidState(1);
		assertEquals("TOA:C,TOA:P", events());
	}

	// ---------------- CoX ----------------

	private CoxRaidDetector cox()
	{
		CoxRaidDetector d = new CoxRaidDetector(client, manager);
		d.updateRaidState(12889);
		return d;
	}

	@Test
	public void coxDryRunWithLateIndicator()
	{
		CoxRaidDetector d = cox();
		d.handleGameObjectSpawned(spawn(ObjectID.RAIDS_REWARD_LOOTBEAM));
		assertEquals("", events());
		varbits.put(VarbitID.RAIDS_CLIENT_REWARDINDICATOR, 1);
		ticks(d, 2);
		d.handleRewardChest(COMMONS);
		assertEquals("COX:C", events());
	}

	@Test
	public void coxOwnPurple()
	{
		CoxRaidDetector d = cox();
		varbits.put(VarbitID.RAIDS_CLIENT_REWARDINDICATOR, 2);
		d.handleGameObjectSpawned(spawn(ObjectID.RAIDS_REWARD_LOOTBEAM));
		d.handleRewardChest(new Item[]{new Item(ItemID.TWISTED_BOW, 1)});
		assertEquals("COX:C,COX:P", events());
	}

	@Test
	public void coxTeammatePurpleNoLongerCountsAsOwn()
	{
		CoxRaidDetector d = cox();
		varbits.put(VarbitID.RAIDS_CLIENT_REWARDINDICATOR, 2);
		d.handleGameObjectSpawned(spawn(ObjectID.RAIDS_REWARD_LOOTBEAM));
		d.handleRewardChest(COMMONS);
		assertEquals("COX:C,COX:T", events());
	}

	@Test
	public void coxDustLightIsNotAPurple()
	{
		CoxRaidDetector d = cox();
		varbits.put(VarbitID.RAIDS_CLIENT_REWARDINDICATOR, 3);
		d.handleGameObjectSpawned(spawn(ObjectID.RAIDS_REWARD_LOOTBEAM));
		d.updateRaidState(1);
		assertEquals("COX:C", events());
	}

	// ---------------- TFA ----------------

	private TfaRaidDetector tfa()
	{
		return new TfaRaidDetector(client, manager);
	}

	private static ChatMessage game(String text)
	{
		ChatMessage m = new ChatMessage();
		m.setType(ChatMessageType.GAMEMESSAGE);
		m.setMessage(text);
		return m;
	}

	private void openTfaChest(TfaRaidDetector d, Item... items)
	{
		containers.put(InventoryID.TFA_CHESTS, items);
		WidgetLoaded w = new WidgetLoaded();
		w.setGroupId(InterfaceID.TFA_CHESTS);
		d.handleWidgetLoaded(w);
	}

	@Test
	public void tfaDryThenOwnPurple()
	{
		TfaRaidDetector d = tfa();
		d.handleChatMessage(game("Your completed Fractured Archive count is: <col=ff0000>1,000</col>."));
		openTfaChest(d, COMMONS);
		d.handleChatMessage(game("Your completed Fractured Archive count is: 1,001."));
		openTfaChest(d, new Item(ItemID.RONDACHE, 1));
		openTfaChest(d, new Item(ItemID.RONDACHE, 1)); // reopening doesn't count again
		assertEquals("TFA:C,TFA:C,TFA:P", events());
	}

	@Test
	public void tfaTeammatePurpleBroadcastBeforeCompletion()
	{
		TfaRaidDetector d = tfa();
		d.handleChatMessage(game("Some Friend found something special: Zorya's tome"));
		d.handleChatMessage(game("Your completed Fractured Archive count is: 7."));
		openTfaChest(d, COMMONS);
		assertEquals("TFA:C,TFA:T", events());
	}

	@Test
	public void tfaOwnBroadcastAndOtherRaidsIgnored()
	{
		TfaRaidDetector d = tfa();
		d.handleChatMessage(game("Your completed Fractured Archive count is: 8."));
		d.handleChatMessage(game("Other Guy found something special: Twisted bow"));
		d.handleChatMessage(game("Jamundy found something special: Obligator"));
		openTfaChest(d, new Item(ItemID.OBLIGATOR_UNCHARGED, 1));
		assertEquals("TFA:C,TFA:P", events());
	}

	@Test
	public void tfaWheelbarrowClaimAfterNextRaidStarts()
	{
		TfaRaidDetector d = tfa();
		d.handleChatMessage(game("Your completed Fractured Archive count is: 9."));
		// left without looting; a teammate broadcast for the next raid arrives later
		d.handleChatMessage(game("Your completed Fractured Archive count is: 10."));
		openTfaChest(d, new Item(ItemID.ASCENSION_CROSSBOWS, 1));
		assertEquals("TFA:C,TFA:C,TFA:P", events());
	}
}
