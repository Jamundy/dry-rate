package com.dryrate;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.lang.reflect.Type;
import java.util.EnumMap;
import java.util.Map;

/**
 * Manager class that handles all dry rate tracking logic
 */
@Slf4j
@Singleton
public class DryRateManager
{
    private static final String CONFIG_GROUP = "dryrate";
    private static final String DATA_KEY = "data";

    private final DryRateConfig config;
    private final ConfigManager configManager;
    private final Map<RaidType, DryRateData> raidData;
    private final Gson gson;
    private final ChatMessageManager chatMessageManager;

    @Inject
    public DryRateManager(DryRateConfig config, ConfigManager configManager, Gson gson, ChatMessageManager chatMessageManager)
    {
        this.config = config;
        this.configManager = configManager;
        this.chatMessageManager = chatMessageManager;
        this.raidData = new EnumMap<>(RaidType.class);
        this.gson = gson; // Use injected Gson from RuneLite
        
        // Initialize data for each raid type
        for (RaidType raidType : RaidType.values())
        {
            raidData.put(raidType, new DryRateData());
        }
    }

    /**
     * Load data from configuration
     */
    public void loadData()
    {
        String dataJson = configManager.getConfiguration(CONFIG_GROUP, DATA_KEY);
        if (dataJson == null || dataJson.isEmpty())
        {
            return;
        }

        try
        {
            // String keys, so data stays readable if raid types are added or reordered
            Type type = new TypeToken<Map<String, DryRateData>>(){}.getType();
            Map<String, DryRateData> loadedData = gson.fromJson(dataJson, type);
            if (loadedData == null)
            {
                return;
            }

            for (Map.Entry<String, DryRateData> entry : loadedData.entrySet())
            {
                try
                {
                    if (entry.getValue() != null)
                    {
                        raidData.put(RaidType.valueOf(entry.getKey()), entry.getValue());
                    }
                }
                catch (IllegalArgumentException e)
                {
                    log.warn("Ignoring saved data for unknown raid type {}", entry.getKey());
                }
            }
        }
        catch (Exception e)
        {
            log.error("Error loading dry rate data", e);
        }
    }

    /**
     * Save data to configuration
     */
    public void saveData()
    {
        try
        {
            Map<String, DryRateData> stringKeyMap = new java.util.HashMap<>();
            for (Map.Entry<RaidType, DryRateData> entry : raidData.entrySet())
            {
                stringKeyMap.put(entry.getKey().name(), entry.getValue());
            }

            configManager.setConfiguration(CONFIG_GROUP, DATA_KEY, gson.toJson(stringKeyMap));
        }
        catch (Exception e)
        {
            log.error("Error saving dry rate data", e);
        }
    }

    /**
     * Handle a raid completion (increment dry streak and total count)
     */
    public void handleRaidCompletion(RaidType raidType)
    {
        if (!isRaidTrackingEnabled(raidType))
        {
            return;
        }

        DryRateData data = raidData.get(raidType);
        if (data != null)
        {
            // Increment dry streak directly on each completion
            data.incrementDryStreak();
            log.debug("Raid completion for {}: Dry streak now {}, total completions {}", 
                raidType, data.getCurrentDryStreak(), data.getTotalCompletions());
            saveData();
        }
    }

    /**
     * Handle the player receiving a unique drop (reset dry streak and increment unique count)
     */
    public void handleUniqueDropReceived(RaidType raidType)
    {
        if (!isRaidTrackingEnabled(raidType))
        {
            return;
        }

        DryRateData data = raidData.get(raidType);
        if (data != null)
        {
            // the completion that dropped the purple is already counted in the streak
            int raidsForThisUnique = data.getCurrentDryStreak();

            // Reset dry streak (this handles history and unique count)
            data.resetDryStreak();

            log.debug("Unique drop for {}: Reset streak from {}, total uniques now {}",
                raidType, raidsForThisUnique, data.getTotalUniques());
            saveData();

            if (config != null && config.showNotifications())
            {
                String after = raidsForThisUnique <= 0 ? ""
                    : " after " + raidsForThisUnique + (raidsForThisUnique == 1 ? " raid" : " raids");
                notifyChat(raidType.getShortName() + " purple" + after + " (unique #" + data.getTotalUniques() + ")");
            }
        }
    }

    private void notifyChat(String text)
    {
        String message = new ChatMessageBuilder()
            .append(ChatColorType.HIGHLIGHT)
            .append("Dry Rate Tracker: ")
            .append(ChatColorType.NORMAL)
            .append(text)
            .build();

        chatMessageManager.queue(QueuedMessage.builder()
            .type(ChatMessageType.CONSOLE)
            .runeLiteFormattedMessage(message)
            .build());
    }

    /**
     * Handle team member receiving unique drop (only reset if config enabled)
     */
    public void handleTeamUniqueDropReceived(RaidType raidType)
    {
        if (!isRaidTrackingEnabled(raidType))
        {
            return;
        }

        // Only reset dry streak if team drops are configured to reset personal streak
        if (config != null && config.teamDropResets())
        {
            DryRateData data = raidData.get(raidType);
            if (data != null)
            {
                int previousStreak = data.getCurrentDryStreak();
                
                // Reset dry streak but don't increment personal unique count
                if (previousStreak > 0)
                {
                    data.getPreviousDryStreaks().add(previousStreak);
                }
                data.setCurrentDryStreak(0);
                
                log.debug("Team unique drop for {}: Reset streak from {} (team drops reset enabled)", 
                    raidType, previousStreak);
                saveData();
            }
        }
        else
        {
            log.debug("Team unique drop for {} ignored (team drops reset disabled)", raidType);
        }
    }

    /**
     * Get dry rate data for a specific raid type
     */
    public DryRateData getRaidData(RaidType raidType)
    {
        return raidData.get(raidType);
    }

    /**
     * Get all raid data
     */
    public Map<RaidType, DryRateData> getAllRaidData()
    {
        return new EnumMap<>(raidData);
    }

    /**
     * Reset dry streak for a specific raid type
     */
    public void resetDryStreak(RaidType raidType)
    {
        DryRateData data = raidData.get(raidType);
        if (data != null)
        {
            data.setCurrentDryStreak(0);
            log.debug("Manually reset dry streak for {}", raidType);
            saveData();
        }
    }

    /**
     * Reset all data for a specific raid type
     */
    public void resetAllData(RaidType raidType)
    {
        raidData.put(raidType, new DryRateData());
        log.debug("Reset all data for {}", raidType);
        saveData();
    }





    /**
     * Check if tracking is enabled for a specific raid type
     */
    private boolean isRaidTrackingEnabled(RaidType raidType)
    {
        if (config == null)
        {
            return true; // Default to enabled if config is not available
        }

        switch (raidType)
        {
            case TOB:
                return config.trackToB();
            case TOA:
                return config.trackToA();
            case COX:
                return config.trackCoX();
            case TFA:
                return config.trackTFA();
            default:
                return true;
        }
    }
} 