package com.dryrate;

import com.dryrate.detectors.RaidDetector;
import com.dryrate.detectors.TobRaidDetector;
import com.dryrate.detectors.ToaRaidDetector;
import com.dryrate.detectors.CoxRaidDetector;
import com.dryrate.detectors.TfaRaidDetector;
import com.google.inject.Provides;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.coords.LocalPoint;

import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@PluginDescriptor(
	name = "Dry Rate Tracker",
	description = "Automatically track dry streaks and unique drops for OSRS raids (ToB, ToA, CoX, TFA)",
	tags = {"raids", "tracking", "statistics", "purple", "unique", "fractured", "archive", "tfa"}
)
public class DryRatePlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private DryRateConfig config;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ConfigManager configManager;

	@Inject
	private DryRateManager dryRateManager;

	// Raid detectors
	@Inject
	private TobRaidDetector tobDetector;
	
	@Inject
	private ToaRaidDetector toaDetector;
	
	@Inject
	private CoxRaidDetector coxDetector;

	@Inject
	private TfaRaidDetector tfaDetector;

	private DryRatePanel panel;
	private NavigationButton navButton;

	// Track current state
	private int previousRegionId = -1;
	private RaidDetector currentDetector = null;
	
	// Map regions to detectors for quick lookup
	private Map<Integer, RaidDetector> regionToDetector;

	@Override
	protected void startUp() throws Exception
	{
		dryRateManager.loadData();

		panel = new DryRatePanel(dryRateManager, config);
		BufferedImage icon = ImageUtil.loadImageResource(getClass(), "/panel_icon.png");

		navButton = NavigationButton.builder()
			.tooltip("Dry Rate Tracker")
			.icon(icon)
			.priority(5)
			.panel(panel)
			.build();
		
		clientToolbar.addNavigation(navButton);

		initializeDetectorMapping();
		setupUICallbacks();

		// The region is read on the next game tick (on the client thread), which also picks up
		// a reward room the player is already standing in when the plugin starts.
		previousRegionId = -1;
		currentDetector = null;
	}

	@Override
	protected void shutDown() throws Exception
	{
		dryRateManager.saveData();
		
		// Remove the panel
		clientToolbar.removeNavigation(navButton);
		
		// Reset all detectors
		if (regionToDetector != null)
		{
			for (RaidDetector detector : regionToDetector.values())
			{
				detector.reset();
			}
		}
		
		tfaDetector.reset();

		// Reset tracking state
		currentDetector = null;
		previousRegionId = -1;
	}

	/**
	 * Initialize the mapping between regions and their corresponding detectors
	 */
	private void initializeDetectorMapping()
	{
		regionToDetector = new HashMap<>();
		regionToDetector.put(tobDetector.getRaidRegion(), tobDetector);
		regionToDetector.put(toaDetector.getRaidRegion(), toaDetector);
		regionToDetector.put(coxDetector.getRaidRegion(), coxDetector);
	}

	/**
	 * Set up UI update callbacks for all detectors
	 */
	private void setupUICallbacks()
	{
		RaidDetector.UIUpdateCallback updateCallback = () ->
		{
			if (panel != null)
			{
				panel.updateDisplay();
			}
		};

		tobDetector.setUIUpdateCallback(updateCallback);
		toaDetector.setUIUpdateCallback(updateCallback);
		coxDetector.setUIUpdateCallback(updateCallback);
		tfaDetector.setUIUpdateCallback(updateCallback);
	}

	/**
	 * Route game object spawned events to the appropriate detector
	 */
	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		// Ensure raid state is up to date before processing objects
		updateRaidState();
		
		if (currentDetector != null)
		{
			currentDetector.handleGameObjectSpawned(event);
		}
	}

	/**
	 * Route wall object spawned events to the appropriate detector
	 */
	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		if (currentDetector != null)
		{
			currentDetector.handleWallObjectSpawned(event);
		}
	}

	/**
	 * Route game tick events to the appropriate detector and update raid state
	 */
	@Subscribe(priority = 7)  // HIGH PRIORITY 
	public void onGameTick(GameTick event)
	{
		updateRaidState();
		
		if (currentDetector != null)
		{
			currentDetector.handleGameTick(event);
		}
	}

	/**
	 * Route varbit changed events to the appropriate detector
	 */
	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (currentDetector != null)
		{
			currentDetector.handleVarbitChanged(event);
		}
	}

	/**
	 * The Fractured Archive is detected from chat + the reward chest, not by region
	 */
	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		tfaDetector.handleChatMessage(event);
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		switch (event.getGroupId())
		{
			case InterfaceID.RAIDS_REWARDS:
				handleRewardChest(coxDetector, InventoryID.RAIDS_REWARDS);
				break;
			case InterfaceID.TOB_CHESTS:
				handleRewardChest(tobDetector, InventoryID.TOB_CHESTS);
				break;
			case InterfaceID.TOA_CHESTS:
				handleRewardChest(toaDetector, InventoryID.TOA_CHESTS);
				break;
			default:
				tfaDetector.handleWidgetLoaded(event);
				break;
		}
	}

	private void handleRewardChest(RaidDetector detector, int inventoryId)
	{
		ItemContainer container = client.getItemContainer(inventoryId);
		if (container != null)
		{
			detector.handleRewardChest(container.getItems());
		}
	}

	/**
	 * Handle config changes by refreshing the panel
	 */
	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (event.getGroup().equals("dryrate"))
		{
			log.debug("Config changed: {} = {}", event.getKey(), event.getNewValue());
			// Refresh the panel to reflect config changes
			if (panel != null)
			{
				panel.forceRefresh();
			}
		}
	}

	/**
	 * Handle game state changes to reset when logging out
	 */
	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			log.debug("Player logged out, resetting state");
			if (currentDetector != null)
			{
				currentDetector.reset();
			}
			currentDetector = null;
			previousRegionId = -1;
		}
	}

	/**
	 * Get the current region ID from the player's location
	 */
	private int getCurrentRegionId()
	{
		Player localPlayer = client.getLocalPlayer();
		if (localPlayer == null)
		{
			return -1;
		}

		LocalPoint localPoint = localPlayer.getLocalLocation();
		if (localPoint == null)
		{
			return -1;
		}

		WorldPoint worldPoint = WorldPoint.fromLocalInstance(client, localPoint);
		if (worldPoint == null)
		{
			return -1;
		}

		return worldPoint.getRegionID();
	}

	/**
	 * Update raid state based on current region and manage detector transitions
	 */
	private void updateRaidState()
	{
		int currentRegionId = getCurrentRegionId();
		
		if (currentRegionId == previousRegionId)
		{
			return; // No region change
		}
		
		// Check if we're entering a new raid region
		RaidDetector newDetector = regionToDetector.get(currentRegionId);
		
		// Handle detector transitions
		if (newDetector != currentDetector)
		{
			// Reset previous detector if we had one
			if (currentDetector != null)
			{
				log.debug("Leaving {} reward room", currentDetector.getRaidType());
				currentDetector.reset();
			}
			
			// Set new detector
			currentDetector = newDetector;
			
			if (currentDetector != null)
			{
				log.debug("Entering {} reward room", currentDetector.getRaidType());
			}
		}
		
		// Update all detectors with current region
		for (RaidDetector detector : regionToDetector.values())
		{
			detector.updateRaidState(currentRegionId);
		}
		
		previousRegionId = currentRegionId;
	}

	@Provides
	DryRateConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DryRateConfig.class);
	}
} 
