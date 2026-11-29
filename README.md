# Dry Rate Tracker Plugin

A RuneLite plugin that tracks your dry streaks for OSRS raids (Chambers of Xeric, Theatre of Blood, Tombs of Amascut and The Fractured Archive).

## Features

- **Automatic Detection**: Uses the reward room objects, varbits and your reward chest to detect completions and purples
- **Multiple Raid Support**: Tracks CoX, ToB, ToA and TFA with raid-specific detection methods
- **Team vs Personal Drops**: Distinguishes between personal and team unique drops
- **Comprehensive Statistics**: Shows current dry streak, total completions, unique drops, longest streak, and average raids per unique
- **Data Persistence**: Your data is saved and persists between game sessions
- **Clean UI**: Sidebar panel with easy-to-read statistics for each raid
- **Manual Reset**: Reset individual dry streaks with confirmation dialogs
- **Flexible Configuration**: Choose whether team drops reset your personal streak

## How It Works

A completion is counted when the raid's reward room is reached. Whether a purple was **yours** is decided by
your own reward chest (or, in ToB and ToA, by the chest/sarcophagus the game shows you). A purple that went to
someone else in your team only resets your streak if **Team drops reset streaks** is on.

**Chambers of Xeric**
- Completion: the loot beam after Olm, once the reward indicator varbit is set (1 = standard, 2 = unique, 3 = dust, 4 = kit)
- The purple light shows for the whole team, so your reward chest decides whether the purple is yours

**Theatre of Blood**
- Completion: the treasure room chests spawn
- The chests show whose they are and whether they hold a purple (mine/not mine, standard/rare); your purple chest or a unique in your reward chest counts as yours

**Tombs of Amascut**
- Completion: the vault chests or sarcophagus spawn
- A purple sarcophagus means someone got a unique; it's yours if you don't have a normal chest of your own (only the recipient can open the sarcophagus), or if a unique appears in your reward interface

**The Fractured Archive**
- Completion: the "Your completed Fractured Archive count is" message
- Your reward chest decides whether the purple is yours, including loot claimed later from the Loot Wheelbarrow; a teammate's purple is recognised from the "found something special" broadcast

### Purples counted
- **CoX:** Dexterous/Arcane prayer scroll, Twisted buckler, Dragon hunter crossbow, Dinh's bulwark, Ancestral hat/top/bottom, Dragon claws, Elder maul, Kodai insignia, Twisted bow
- **ToB:** Avernic defender hilt, Ghrazi rapier, Sanguinesti staff, Justiciar faceguard/chestguard/legguards, Scythe of vitur
- **ToA:** Osmumten's fang, Lightbearer, Elidinis' ward, Masori mask/body/chaps, Tumeken's shadow
- **TFA:** Archivist's folio, Horn of Bran, Zorya's tome, Rondache, Ascension crossbows, Obligator

Pets, Metamorphic dust and ornament kits don't end a dry streak.

## Usage

1. Install and enable the plugin
2. Complete raids as normal - the plugin will automatically detect completions and drops
3. Check your dry streaks in the sidebar panel
4. Configure whether team drops reset your personal streak in settings
5. Use the reset buttons if you need to manually reset a counter

## Configuration

The plugin includes several configuration options:
- **Track** each raid on or off (CoX, ToB, ToA, TFA)
- **Purple chat message**: posts how many raids a purple took
- **Team drops reset streaks**: choose whether a teammate's purple resets your personal dry streak
- **Confirm resets**: ask before a manual streak reset (a full reset always asks)

## Building and testing

```bash
./gradlew build   # compile and run the unit tests
./gradlew run     # start a RuneLite development client with the plugin loaded
```

## Installation

1. Build the plugin using the command above
2. The built JAR will be in `build/libs/`
3. Install through RuneLite's plugin hub or load as an external plugin

---

## Changelog

### Fractured Archive update
- Added The Fractured Archive
- Fixed purples not being detected in ToB and ToA: the chests and sarcophagus spawn as parent objects whose
  visible variant has to be resolved, so the old object-ID checks never matched
- Fixed a teammate's CoX purple counting as your own
- "Purple chat message" and "Confirm resets" settings now work
- Starting the plugin inside a reward room now tracks that raid
- Cleaner panel: raids in release order, stats in aligned columns (large numbers no longer overflow),
  side-by-side "Reset streak" / "Reset all" buttons, raids with tracking turned off are hidden

### v2.0.2 - Critical Detection Fixes
**🐛 Critical fixes for all raid detectors**

#### 🛠️ Fixed Detection Issues
- **Fixed TOB detector**: Added missing chest IDs (33086-33090) that actually spawn in the room, simplified detection logic
- **Fixed TOA detector**: Corrected object IDs to use actual spawning objects (29994 for player chest, 46220 for non-purple sarcophagus, 44787/44788 for vault chests)
- **Fixed CoX detector**: Added GameTick event handling to properly detect raid completion - light object spawns on room entry but only becomes active after Olm dies
- **Removed POH test detector**: Cleaned up test components that were no longer needed

#### 🔧 Performance Improvements
- **Reduced log spam**: Converted verbose logging from info to debug level across all detectors
- **Anti-spam logging**: Implemented smarter logging that only shows essential information
- **Improved completion timing**: All detectors now trigger at the correct moment (chest spawn for TOB/TOA, light activation for CoX)

#### 🎯 Detection Accuracy
- **TOB**: Now reliably detects all chest spawns and correctly identifies purple vs regular chests
- **TOA**: Now detects all completion types and properly distinguishes unique drops
- **CoX**: Now properly waits for Olm death before counting completion, preventing false positives

#### 🧹 Code Cleanup
- Removed complex party tracking and impostor ID logic that was causing issues
- Simplified all detectors to use direct object ID matching patterns
- Updated UI terminology from "Master Reset" to "Full Reset" for clarity

### v2.0.1 - Bug Fixes and Full Reset
**🐛 Bug fixes and new reset functionality**

#### ✨ New Features
- **Full Reset button**: Added a new "Full Reset" button that completely resets all data for a raid type (dry streak, total completions, total uniques, longest dry streak)
- **Average dry streak display**: Added overall average dry streak calculation (total completions ÷ total uniques) to show average raids per unique drop
- **Enhanced UI**: Improved button layout with both Manual Reset and Full Reset options

#### 🐛 Bug Fixes
- **Fixed manual reset bug**: Manual reset button was incorrectly incrementing unique count instead of just resetting dry streak
- **Fixed ToA detection**: Added detection for regular ToA chest objects (41696, 44786) - previously only detected sarcophagus (purple drops), missing all regular completions
- **Fixed test methods**: Test Unique and bulk test methods now properly increment completion count when simulating unique drops
- Manual reset now properly only resets current dry streak to 0 without affecting other statistics

#### 🔧 UI Improvements
- Added clear distinction between Manual Reset (dry streak only) and Full Reset (everything)
- Full Reset button has red styling to indicate destructive action
- Enhanced confirmation dialog for full reset with detailed explanation of what gets reset

### v2.0.0 - Object Detection Rewrite
**🚀 Major Update: Complete detection system overhaul**

#### ✨ New Features
- **Object-based detection**: Complete rewrite from chat message parsing to actual in-game object detection
- **Team vs Personal drops**: Plugin now distinguishes between personal and team unique drops
- **Region-based raid detection**: Uses region IDs to automatically detect when you enter/leave raids
- **Raid-specific detection methods**: Each raid type uses its own optimized detection system
- **Team drop configuration**: New setting to choose whether team drops reset your personal streak

#### 🔧 Technical Improvements
- **100% reliable detection**: No longer depends on chat messages or game language
- **Varbit integration**: Uses game state varbits for accurate unique drop detection
- **Enhanced logging**: Comprehensive debug logging for troubleshooting
- **State management**: Improved tracking of raid state and chest handling

#### 🏗️ Detection Method Changes
- **ToB**: Now detects loot chest objects (32990-32993) instead of chat messages
- **ToA**: Now detects regular chest objects (41696, 44786) for completions + sarcophagus wall objects (46221) + varbits (14373) for uniques instead of chat messages  
- **CoX**: Now detects light objects (28848) + varbits (5456) instead of chat messages

#### 🐛 Fixes
- Fixed false positives from chat message parsing
- Fixed missed detections due to chat spam or language differences
- Improved accuracy of unique drop detection
- Better handling of team scenarios

#### ⚠️ Breaking Changes
- No longer requires specific chat messages to function
- Detection behavior may be more accurate, potentially showing different dry streak numbers
- Team drop handling now configurable (previously always counted team drops)