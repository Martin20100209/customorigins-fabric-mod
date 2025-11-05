# Custom Origins Mod for Minecraft 1.21.1 (Fabric)

A comprehensive Fabric mod that automatically assigns custom origins to specific players based on their usernames and integrates seamlessly with the Origins mod ecosystem.

## Features

### 🎯 **Automatic Origin Assignment**
- Players are automatically assigned specific origins based on their Minecraft username
- No manual selection required - origins are applied instantly on login
- Supports all custom origins from the UserAbilities.txt specification

### 🌟 **Custom Origins Included**
- **Water Origin** (Fishy01003) - Master of aquatic environments
- **Nature Origin** (52bm) - Connected to plant life and forests  
- **Swamp Origin** (Green_boii) - Poison-resistant swamp dweller
- **Stone Origin** (Balo01003) - Durable earth manipulator
- **Echo Origin** (Temsync) - Void-touched speedster
- **Fire Origin** (Polocol) - Flame-resistant pyromancer
- **Frost Origin** (Snowfester) - Ice-wielding frost walker
- **Amphibian Origin** (Fkoe) - High-jumping water lover
- **Shadow Origin** (_Kitax) - Darkness-dwelling stealth master

### ⚡ **Progressive Ability System**
- **Ability 1** unlocks after 30 minutes of playtime
- **Ability 2** unlocks after 4 hours of playtime  
- **Ability 3** unlocks after 16 hours of playtime
- Advancement completion accelerates unlock progress

### 🎁 **Warden Loot Enhancement**
- Wardens now drop Totems of Undying with 100% chance
- Configurable loot table modifications

## Installation

### Prerequisites
- **Minecraft Java Edition 1.21.1**
- **Fabric Loader 0.15.11 or higher**
- **Fabric API 0.105.0+1.21.1 or higher**
- **Origins Mod 1.13.0-alpha.9 or higher**

### For Players

1. **Install Fabric Loader**
   ```
   Download from: https://fabricmc.net/use/installer/
   ```

2. **Download Required Mods**
   - [Fabric API](https://modrinth.com/mod/fabric-api)
   - [Origins Mod](https://modrinth.com/mod/origins)

3. **Build and Install Custom Origins Mod**
   - Download the mod files from this repository
   - Follow the building instructions below
   - Place the built JAR file in your `mods` folder

### For Server Owners

1. **Server Setup**
   - Use Fabric server jar for Minecraft 1.21.1
   - Install Fabric API and Origins mod in server `mods` folder
   - Add the Custom Origins mod JAR file

2. **Configuration**
   - The mod works out-of-the-box with predefined username assignments
   - Players will automatically receive their assigned origins on first login

## Building the Mod

### Requirements
- **Java 21 JDK** (Required for Minecraft 1.21.1)
- **Git** (for cloning the repository)

### Build Steps

1. **Clone/Download the Repository**
   ```bash
   git clone https://github.com/Martin20100209/customorigins-fabric-mod.git
   cd customorigins-fabric-mod
   ```

2. **Build the Mod**
   ```bash
   # On Windows
   ./gradlew build
   
   # On macOS/Linux  
   ./gradlew build
   ```

3. **Locate the Built JAR**
   - The compiled mod will be in `build/libs/`
   - Look for `customorigins-1.0.0.jar`

## Username to Origin Assignments

The following players will automatically receive their assigned origins:

| Username | Origin | Magic Type | Key Abilities |
|----------|--------|------------|---------------|
| Fishy01003 | Water Origin | Water | Bubble Shot, Water Current, Aquatic Adaptation |
| 52bm | Nature Origin | Nature | Thorn Whip, Seed Barrage, Dream Catcher |
| Green_boii | Swamp Origin | Swamp | Poison Dart, Toxic Cloud, Slime Bounce |
| Balo01003 | Stone Origin | Stone | Ground Slam, Stone Wall, Petrify |
| Temsync | Echo Origin | Echo/Void | Phantom Strike, Echo Clone, Void Rupture |
| Polocol | Fire Origin | Fire | Fireball, Inferno Ring, Explosive Burst |
| Snowfester | Frost Origin | Frost | Frozen Shot, Frozen Ground, Cryogenic Stasis |
| Fkoe | Amphibian Origin | Amphibian | Seismic Slam, Sticky Tongue, Metamorphosis |
| _Kitax | Shadow Origin | Shadow | Shadow Blink, Shadow Clone, Shadow Merge |

## Ability Activation

### Controls
- **Ability 1**: Sneak + Right-click (30min unlock)
- **Ability 2**: Sprint + Right-click (4hr unlock)  
- **Ability 3**: Sneak + Sprint + Right-click (16hr unlock)

### Cooldowns
- Each ability has individual cooldowns ranging from 8-45 seconds
- Cooldowns are tracked per-player and persist across sessions

## Technical Details

### Compatibility
- **Minecraft Version**: 1.21.1
- **Mod Loader**: Fabric
- **Java Version**: 21 (Required)
- **Dependencies**: Fabric API, Origins Mod

### Architecture
- **Event-driven**: Uses Fabric API events for player management
- **Data persistence**: Player progress tracked across sessions  
- **Origin integration**: Seamless compatibility with Origins mod
- **Performance optimized**: Efficient cooldown and ability tracking

### Download
You can download the mod from GitHub: https://github.com/Martin20100209/customorigins-fabric-mod

## License

This project is licensed under the MIT License.

## Support

For issues, questions, or contributions:
- Create an issue on GitHub
- Check the troubleshooting section in the full README
- Review server logs for error messages

---

**Note**: This mod is designed specifically for Fabric and will not work with Forge. Make sure you're using the correct mod loader before installation.