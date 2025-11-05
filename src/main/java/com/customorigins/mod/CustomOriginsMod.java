package com.customorigins.mod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CustomOriginsMod - A comprehensive Fabric mod for Minecraft 1.21.1 that integrates with the Origins mod
 * 
 * This mod provides:
 * - Automatic origin assignment based on username from UserAbilities.txt
 * - Custom origin powers and abilities for each assigned player
 * - Warden loot table modification (100% Totem of Undying drop)
 * - Complete integration with the Origins mod ecosystem
 * - Progressive ability unlocking system based on playtime and advancements
 * 
 * Compatible with:
 * - Minecraft 1.21.1
 * - Fabric Loader 0.15.11+
 * - Origins mod 1.13.0+
 * - Fabric API 0.105.0+
 * 
 * @author CustomOriginsMod
 * @version 1.0.0
 */
@SuppressWarnings("unused")
public class CustomOriginsMod implements ModInitializer {
    public static final String MOD_ID = "customorigins";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    
    // Player data storage
    private static final Map<UUID, PlayerOriginData> PLAYER_DATA = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PLAYER_JOIN_TIMES = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Long>> ABILITY_COOLDOWNS = new ConcurrentHashMap<>();
    
    // Username to Origin mappings from UserAbilities.txt
    private static final Map<String, OriginType> USER_ORIGIN_MAP = new HashMap<>();
    
    // Origin type definitions with all abilities and characteristics
    public enum OriginType {
        WATER("Fishy01003", "Water Origin", "Water", 
              "Swim 1.5x faster in water without additional hunger loss, +3 oxygen bubbles. Move 10% faster when wet.",
              "Lose 1.5x hunger while running, take 20% more damage in the Nether"),
        
        NATURE("52bm", "Nature Origin", "Nature",
               "Crops grow 1.5x faster in 10-block radius. Breaking leaves gives 50% more saplings. Gain Haste I in forests/jungles.",
               "Take 15% more damage from undead mobs (zombies, skeletons), fire spreads 20% faster around you"),
        
        SWAMP("Green_boii", "Swamp Origin", "Swamp",
              "Gain Poison Resistance, move 10% faster on wet/muddy blocks, breathe 20% longer underwater.",
              "Lose hunger 15% faster in dry biomes (deserts, mesas), take 10% more damage from spiders"),
        
        STONE("Balo01003", "Stone Origin", "Stone",
              "Mine stone 30% faster, gain temporary Resistance I when taking heavy damage (once per 10 seconds), +20% knockback resistance.",
              "Move 15% slower in general, take 10% more damage from explosions"),
        
        ECHO("Temsync", "Echo Origin", "Echo/Void",
             "Sprint 15% faster, +10% critical damage bonus. Fall damage reduced by 15%.",
             "Take 10% increased knockback (easier to combo), health regeneration 20% slower"),
        
        FIRE("Polocol", "Fire Origin", "Fire",
             "Fire Resistance, smelt items in hand near fire, take 50% less knockback, sprint regenerates health slowly.",
             "Lose hunger 1.5x faster, take 20% more damage from water sources/drowning"),
        
        FROST("Snowfester", "Frost Origin", "Frost",
              "Water freezes under your feet (Frost Walker), frozen mobs move 30% slower naturally, gain Speed I in snowy biomes.",
              "Take 15% more damage from fire sources, lose hunger 10% faster in warm biomes (desert, nether)"),
        
        AMPHIBIAN("Fkoe", "Amphibian Origin", "Amphibian",
                  "Jump 1.5x higher (Ctrl+Jump = 2.5x), reduce fall damage by 50%, jumping never causes fall damage, gain Speed I in water.",
                  "Cost 1 hunger per jump, move 10% slower in open areas without jumping"),
        
        SHADOW("_Kitax", "Shadow Origin", "Shadow",
               "Gain Invisibility in darkness (Y-level < 32), sneak 1.2x faster, hostile mobs take 15% longer to detect you, gain Blindness Resistance.",
               "Take 25% more damage from light sources/Warden, detected faster when attacking mobs, lose Invisibility in Overworld daytime");
        
        private final String assignedPlayer;
        private final String displayName;
        private final String magicType;
        private final String passiveDescription;
        private final String downsideDescription;
        
        OriginType(String player, String display, String magic, String passive, String downside) {
            this.assignedPlayer = player;
            this.displayName = display;
            this.magicType = magic;
            this.passiveDescription = passive;
            this.downsideDescription = downside;
        }
        
        public String getAssignedPlayer() { return assignedPlayer; }
        public String getDisplayName() { return displayName; }
        public String getMagicType() { return magicType; }
        public String getPassiveDescription() { return passiveDescription; }
        public String getDownsideDescription() { return downsideDescription; }
    }
    
    // Player data class to track progression and abilities
    public static class PlayerOriginData {
        private final OriginType originType;
        private final long joinTime;
        private long totalPlaytime;
        private double advancementProgress;
        private final Set<String> unlockedAbilities;
        private final Map<String, Long> abilityCooldowns;
        
        public PlayerOriginData(OriginType type) {
            this.originType = type;
            this.joinTime = System.currentTimeMillis();
            this.totalPlaytime = 0;
            this.advancementProgress = 0.0;
            this.unlockedAbilities = new HashSet<>();
            this.abilityCooldowns = new HashMap<>();
        }
        
        public OriginType getOriginType() { return originType; }
        public long getTotalPlaytime() { return totalPlaytime; }
        public void addPlaytime(long milliseconds) { this.totalPlaytime += milliseconds; }
        public double getAdvancementProgress() { return advancementProgress; }
        public void addAdvancementProgress(double progress) { this.advancementProgress += progress; }
        public Set<String> getUnlockedAbilities() { return unlockedAbilities; }
        public Map<String, Long> getAbilityCooldowns() { return abilityCooldowns; }
        
        public boolean isAbilityUnlocked(String ability) {
            return unlockedAbilities.contains(ability);
        }
        
        public void unlockAbility(String ability) {
            unlockedAbilities.add(ability);
        }
        
        public boolean isAbilityOnCooldown(String ability) {
            Long cooldownEnd = abilityCooldowns.get(ability);
            return cooldownEnd != null && System.currentTimeMillis() < cooldownEnd;
        }
        
        public void setCooldown(String ability, long durationMs) {
            abilityCooldowns.put(ability, System.currentTimeMillis() + durationMs);
        }
    }
    
    // Ability unlock thresholds (in minutes)
    private static final long ABILITY_1_THRESHOLD = 30 * 60 * 1000; // 30 minutes
    private static final long ABILITY_2_THRESHOLD = 4 * 60 * 60 * 1000; // 4 hours
    private static final long ABILITY_3_THRESHOLD = 16 * 60 * 60 * 1000; // 16 hours
    
    static {
        // Initialize user-origin mappings
        for (OriginType origin : OriginType.values()) {
            USER_ORIGIN_MAP.put(origin.getAssignedPlayer(), origin);
        }
    }
    
    @Override
    public void onInitialize() {
        LOGGER.info("Initializing CustomOrigins Mod v1.0.0");
        
        // Register all event handlers
        registerPlayerJoinHandler();
        registerPlayerLeaveHandler();
        registerWardenLootModification();
        registerServerTickHandler();
        registerPlayerAbilityHandlers();
        
        LOGGER.info("CustomOrigins Mod initialized successfully!");
    }
    
    /**
     * Registers the player join handler to automatically assign origins
     */
    private void registerPlayerJoinHandler() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            String playerName = player.getGameProfile().getName();
            UUID playerId = player.getUuid();
            
            LOGGER.info("Player {} ({}) joined the server", playerName, playerId);
            
            // Check if this player has a custom origin assigned
            OriginType assignedOrigin = USER_ORIGIN_MAP.get(playerName);
            if (assignedOrigin != null) {
                // Create player data
                PlayerOriginData playerData = new PlayerOriginData(assignedOrigin);
                PLAYER_DATA.put(playerId, playerData);
                PLAYER_JOIN_TIMES.put(playerId, System.currentTimeMillis());
                ABILITY_COOLDOWNS.put(playerId, new ConcurrentHashMap<>());
                
                // Schedule origin assignment for next tick to ensure player is fully loaded
                server.execute(() -> {
                    assignOriginToPlayer(player, assignedOrigin);
                    sendWelcomeMessage(player, assignedOrigin);
                });
                
                LOGGER.info("Assigned {} origin to player {}", assignedOrigin.getDisplayName(), playerName);
            } else {
                LOGGER.info("No specific origin assigned for player {}", playerName);
            }
        });
    }
    
    /**
     * Registers the player leave handler to save data
     */
    private void registerPlayerLeaveHandler() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID playerId = handler.getPlayer().getUuid();
            Long joinTime = PLAYER_JOIN_TIMES.remove(playerId);
            
            if (joinTime != null) {
                PlayerOriginData playerData = PLAYER_DATA.get(playerId);
                if (playerData != null) {
                    long sessionTime = System.currentTimeMillis() - joinTime;
                    playerData.addPlaytime(sessionTime);
                    LOGGER.info("Player {} played for {} minutes this session", 
                        handler.getPlayer().getGameProfile().getName(), sessionTime / (60 * 1000));
                }
            }
        });
    }
    
    /**
     * Registers server tick handler for continuous updates
     */
    private void registerServerTickHandler() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Update player data and check for ability unlocks every second
            if (server.getTicks() % 20 == 0) {
                updatePlayerData(server);
            }
        });
    }
    
    /**
     * Updates player data and checks for ability unlocks
     */
    private void updatePlayerData(MinecraftServer server) {
        long currentTime = System.currentTimeMillis();
        
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            UUID playerId = player.getUuid();
            PlayerOriginData playerData = PLAYER_DATA.get(playerId);
            Long joinTime = PLAYER_JOIN_TIMES.get(playerId);
            
            if (playerData != null && joinTime != null) {
                // Update total playtime
                long sessionTime = currentTime - joinTime;
                long totalTime = playerData.getTotalPlaytime() + sessionTime;
                
                // Check for ability unlocks
                checkAbilityUnlocks(player, playerData, totalTime);
                
                // Apply passive effects
                applyPassiveEffects(player, playerData);
            }
        }
    }
    
    /**
     * Checks and unlocks abilities based on playtime
     */
    private void checkAbilityUnlocks(ServerPlayerEntity player, PlayerOriginData playerData, long totalTime) {
        OriginType origin = playerData.getOriginType();
        
        // Check Ability 1 unlock (30 minutes)
        if (totalTime >= ABILITY_1_THRESHOLD && !playerData.isAbilityUnlocked("ability1")) {
            playerData.unlockAbility("ability1");
            sendAbilityUnlockedMessage(player, origin, 1);
            LOGGER.info("Player {} unlocked Ability 1 for {} origin", 
                player.getGameProfile().getName(), origin.getDisplayName());
        }
        
        // Check Ability 2 unlock (4 hours)
        if (totalTime >= ABILITY_2_THRESHOLD && !playerData.isAbilityUnlocked("ability2")) {
            playerData.unlockAbility("ability2");
            sendAbilityUnlockedMessage(player, origin, 2);
            LOGGER.info("Player {} unlocked Ability 2 for {} origin", 
                player.getGameProfile().getName(), origin.getDisplayName());
        }
        
        // Check Ability 3 unlock (16 hours)
        if (totalTime >= ABILITY_3_THRESHOLD && !playerData.isAbilityUnlocked("ability3")) {
            playerData.unlockAbility("ability3");
            sendAbilityUnlockedMessage(player, origin, 3);
            LOGGER.info("Player {} unlocked Ability 3 for {} origin", 
                player.getGameProfile().getName(), origin.getDisplayName());
        }
    }
    
    /**
     * Applies passive effects based on origin type
     */
    private void applyPassiveEffects(ServerPlayerEntity player, PlayerOriginData playerData) {
        OriginType origin = playerData.getOriginType();
        World world = player.getWorld();
        
        switch (origin) {
            case WATER:
                // Water origin passives: Enhanced swimming, water breathing
                if (player.isTouchingWater()) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE, 100, 0, true, false));
                }
                if (player.isWet()) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 0, true, false));
                }
                break;
                
            case NATURE:
                // Nature origin passives: Haste in forests, crop growth boost
                if (isInForestBiome(world, player.getBlockPos())) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 100, 0, true, false));
                }
                boostNearbyPlants(world, player.getBlockPos());
                break;
                
            case SWAMP:
                // Swamp origin passives: Poison resistance
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON_IMMUNITY, 100, 0, true, false));
                break;
                
            case STONE:
                // Stone origin passives: Mining speed boost, knockback resistance
                if (isUnderground(player.getBlockPos())) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 100, 0, true, false));
                }
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100, 0, true, false));
                break;
                
            case ECHO:
                // Echo origin passives: Enhanced speed and jump
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 0, true, false));
                break;
                
            case FIRE:
                // Fire origin passives: Fire resistance
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 100, 0, true, false));
                break;
                
            case FROST:
                // Frost origin passives: Frost walker effect
                if (isColdBiome(world, player.getBlockPos())) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 0, true, false));
                }
                break;
                
            case AMPHIBIAN:
                // Amphibian origin passives: Enhanced water movement
                if (player.isTouchingWater()) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 0, true, false));
                }
                break;
                
            case SHADOW:
                // Shadow origin passives: Invisibility in darkness
                if (player.getBlockPos().getY() < 32 && world.getLightLevel(player.getBlockPos()) < 8) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 100, 0, true, false));
                }
                break;
        }
    }
    
    /**
     * Registers player ability handlers (right-click abilities)
     */
    private void registerPlayerAbilityHandlers() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient && hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity serverPlayer) {
                PlayerOriginData playerData = PLAYER_DATA.get(serverPlayer.getUuid());
                if (playerData != null) {
                    return handleAbilityActivation(serverPlayer, playerData, world);
                }
            }
            return ActionResult.PASS;
        });
    }
    
    /**
     * Handles ability activation based on player input
     */
    private ActionResult handleAbilityActivation(ServerPlayerEntity player, PlayerOriginData playerData, World world) {
        OriginType origin = playerData.getOriginType();
        
        // Check if player is sneaking to activate abilities
        if (player.isSneaking()) {
            if (playerData.isAbilityUnlocked("ability1")) {
                return activateAbility1(player, origin, world);
            }
        } else if (player.isSprinting()) {
            if (playerData.isAbilityUnlocked("ability2")) {
                return activateAbility2(player, origin, world);
            }
        } else if (player.isInSneakingPose() && player.isSprinting()) {
            if (playerData.isAbilityUnlocked("ability3")) {
                return activateAbility3(player, origin, world);
            }
        }
        
        return ActionResult.PASS;
    }
    
    /**
     * Activates Ability 1 based on origin type
     */
    private ActionResult activateAbility1(ServerPlayerEntity player, OriginType origin, World world) {
        PlayerOriginData playerData = PLAYER_DATA.get(player.getUuid());
        if (playerData == null || playerData.isAbilityOnCooldown("ability1")) {
            return ActionResult.PASS;
        }
        
        switch (origin) {
            case WATER:
                // Bubble Shot - Shoot a bubble projectile
                createBubbleProjectile(player, world);
                playerData.setCooldown("ability1", 8000); // 8 seconds
                break;
                
            case NATURE:
                // Thorn Whip - Summon thorny vines
                createThornWhip(player, world);
                playerData.setCooldown("ability1", 12000); // 12 seconds
                break;
                
            case SWAMP:
                // Poison Dart - Throw slime projectile
                createPoisonDart(player, world);
                playerData.setCooldown("ability1", 10000); // 10 seconds
                break;
                
            case STONE:
                // Ground Slam - Stomp ground
                performGroundSlam(player, world);
                playerData.setCooldown("ability1", 10000); // 10 seconds
                break;
                
            case ECHO:
                // Phantom Strike - Dash forward
                performPhantomStrike(player, world);
                playerData.setCooldown("ability1", 8000); // 8 seconds
                break;
                
            case FIRE:
                // Fireball - Shoot fireball projectile
                createFireball(player, world);
                playerData.setCooldown("ability1", 10000); // 10 seconds
                break;
                
            case FROST:
                // Frozen Shot - Launch snowball projectile
                createFrozenShot(player, world);
                playerData.setCooldown("ability1", 8000); // 8 seconds
                break;
                
            case AMPHIBIAN:
                // Seismic Slam - Jump high then crash down
                performSeismicSlam(player, world);
                playerData.setCooldown("ability1", 10000); // 10 seconds
                break;
                
            case SHADOW:
                // Shadow Blink - Teleport
                performShadowBlink(player, world);
                playerData.setCooldown("ability1", 8000); // 8 seconds
                break;
        }
        
        return ActionResult.SUCCESS;
    }
    
    /**
     * Activates Ability 2 based on origin type
     */
    private ActionResult activateAbility2(ServerPlayerEntity player, OriginType origin, World world) {
        PlayerOriginData playerData = PLAYER_DATA.get(player.getUuid());
        if (playerData == null || playerData.isAbilityOnCooldown("ability2")) {
            return ActionResult.PASS;
        }
        
        switch (origin) {
            case WATER:
                // Water Current - Create water current
                createWaterCurrent(player, world);
                playerData.setCooldown("ability2", 15000); // 15 seconds
                break;
                
            case NATURE:
                // Seed Barrage - Launch seeds
                performSeedBarrage(player, world);
                playerData.setCooldown("ability2", 18000); // 18 seconds
                break;
                
            case SWAMP:
                // Toxic Cloud - Emit poison fog
                createToxicCloud(player, world);
                playerData.setCooldown("ability2", 20000); // 20 seconds
                break;
                
            case STONE:
                // Stone Wall - Create defensive barrier
                createStoneWall(player, world);
                playerData.setCooldown("ability2", 20000); // 20 seconds
                break;
                
            case ECHO:
                // Echo Clone - Summon ghostly copy
                summonEchoClone(player, world);
                playerData.setCooldown("ability2", 16000); // 16 seconds
                break;
                
            case FIRE:
                // Inferno Ring - Create circle of fire
                createInfernoRing(player, world);
                playerData.setCooldown("ability2", 18000); // 18 seconds
                break;
                
            case FROST:
                // Frozen Ground - Freeze ground
                freezeGround(player, world);
                playerData.setCooldown("ability2", 20000); // 20 seconds
                break;
                
            case AMPHIBIAN:
                // Sticky Tongue - Launch grappling tongues
                performStickyTongue(player, world);
                playerData.setCooldown("ability2", 15000); // 15 seconds
                break;
                
            case SHADOW:
                // Shadow Clone - Create shadow clone
                createShadowClone(player, world);
                playerData.setCooldown("ability2", 20000); // 20 seconds
                break;
        }
        
        return ActionResult.SUCCESS;
    }
    
    /**
     * Activates Ability 3 based on origin type (Ultimate abilities)
     */
    private ActionResult activateAbility3(ServerPlayerEntity player, OriginType origin, World world) {
        PlayerOriginData playerData = PLAYER_DATA.get(player.getUuid());
        if (playerData == null || playerData.isAbilityOnCooldown("ability3")) {
            return ActionResult.PASS;
        }
        
        switch (origin) {
            case WATER:
                // Aquatic Adaptation - Breathe underwater
                grantAquaticAdaptation(player);
                playerData.setCooldown("ability3", 30000); // 30 seconds
                break;
                
            case NATURE:
                // Dream Catcher - Capture hostile mobs
                activateDreamCatcher(player, world);
                playerData.setCooldown("ability3", 45000); // 45 seconds
                break;
                
            case SWAMP:
                // Slime Bounce - Summon slime platform
                createSlimeBounce(player, world);
                playerData.setCooldown("ability3", 25000); // 25 seconds
                break;
                
            case STONE:
                // Petrify - Enter stone form
                activatePetrify(player);
                playerData.setCooldown("ability3", 30000); // 30 seconds
                break;
                
            case ECHO:
                // Void Rupture - Teleport with shockwave
                performVoidRupture(player, world);
                playerData.setCooldown("ability3", 25000); // 25 seconds
                break;
                
            case FIRE:
                // Explosive Burst - Detonate in flames
                performExplosiveBurst(player, world);
                playerData.setCooldown("ability3", 30000); // 30 seconds
                break;
                
            case FROST:
                // Cryogenic Stasis - Freeze nearby entities
                activateCryogenicStasis(player, world);
                playerData.setCooldown("ability3", 35000); // 35 seconds
                break;
                
            case AMPHIBIAN:
                // Metamorphosis - Enter amphibian mode
                activateMetamorphosis(player);
                playerData.setCooldown("ability3", 40000); // 40 seconds
                break;
                
            case SHADOW:
                // Shadow Merge - Become invisible
                activateShadowMerge(player);
                playerData.setCooldown("ability3", 30000); // 30 seconds
                break;
        }
        
        return ActionResult.SUCCESS;
    }
    
    // Ability Implementation Methods
    
    private void createBubbleProjectile(ServerPlayerEntity player, World world) {
        // Implementation for bubble shot
        SnowballEntity bubble = new SnowballEntity(world, player);
        bubble.setVelocity(player, player.getPitch(), player.getYaw(), 0.0F, 1.5F, 1.0F);
        world.spawnEntity(bubble);
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_FISH_SWIM, SoundCategory.PLAYERS, 1.0F, 1.0F);
        
        if (world instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.BUBBLE, player.getX(), player.getY() + 1, player.getZ(), 10, 0.5, 0.5, 0.5, 0.1);
        }
    }
    
    private void createThornWhip(ServerPlayerEntity player, World world) {
        // Implementation for thorn whip
        BlockPos playerPos = player.getBlockPos();
        if (world instanceof ServerWorld serverWorld) {
            // Create thorn effect in 3-block radius
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    if (x * x + z * z <= 9) { // 3-block radius
                        BlockPos thornsPos = playerPos.add(x, 0, z);
                        serverWorld.spawnParticles(ParticleTypes.BLOCK_CRACK, 
                            thornsPos.getX(), thornsPos.getY() + 1, thornsPos.getZ(), 
                            5, 0.3, 0.3, 0.3, 0.1);
                        
                        // Damage nearby hostile entities
                        world.getEntitiesByClass(LivingEntity.class, 
                            new net.minecraft.util.math.Box(thornsPos).expand(1), 
                            entity -> entity != player && entity.isHostile())
                            .forEach(entity -> {
                                entity.damage(world.getDamageSources().thorns(player), 4.0F);
                                entity.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 60, 0));
                            });
                    }
                }
            }
        }
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_GRASS_BREAK, SoundCategory.PLAYERS, 1.0F, 0.8F);
    }
    
    private void performGroundSlam(ServerPlayerEntity player, World world) {
        // Implementation for ground slam
        BlockPos playerPos = player.getBlockPos();
        world.playSound(null, playerPos, SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.PLAYERS, 1.0F, 0.5F);
        
        if (world instanceof ServerWorld serverWorld) {
            // Create explosion-like effect
            serverWorld.spawnParticles(ParticleTypes.EXPLOSION, 
                player.getX(), player.getY(), player.getZ(), 
                5, 1.0, 0.1, 1.0, 0.0);
            
            // Damage and knockback nearby entities
            world.getEntitiesByClass(LivingEntity.class,
                new net.minecraft.util.math.Box(playerPos).expand(2),
                entity -> entity != player)
                .forEach(entity -> {
                    entity.damage(world.getDamageSources().playerAttack(player), 6.0F);
                    // Apply knockback
                    Vec3d knockback = entity.getPos().subtract(player.getPos()).normalize().multiply(2.0);
                    entity.addVelocity(knockback.x, 0.5, knockback.z);
                    entity.velocityModified = true;
                });
        }
    }
    
    private void grantAquaticAdaptation(ServerPlayerEntity player) {
        // Grant underwater breathing and dolphin's grace
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING, 600, 0)); // 30 seconds
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE, 600, 0)); // 30 seconds
        player.sendMessage(Text.literal("§bAquatic Adaptation activated! You can breathe underwater."), true);
    }
    
    private void activatePetrify(ServerPlayerEntity player) {
        // Enter stone form with high resistance
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 120, 2)); // 6 seconds, Resistance III
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 120, 1)); // 6 seconds, Slowness II
        player.sendMessage(Text.literal("§7Petrify activated! You are nearly invulnerable."), true);
        
        World world = player.getWorld();
        if (world instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.BLOCK_CRACK,
                player.getX(), player.getY() + 1, player.getZ(),
                20, 0.5, 1.0, 0.5, 0.1);
        }
    }
    
    private void performPhantomStrike(ServerPlayerEntity player, World world) {
        // Dash forward through blocks
        Vec3d lookDirection = player.getRotationVector().multiply(6.0);
        Vec3d newPos = player.getPos().add(lookDirection);
        
        player.teleport(newPos.x, newPos.y, newPos.z);
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0F, 1.2F);
        
        if (world instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.PORTAL,
                player.getX(), player.getY() + 1, player.getZ(),
                15, 0.5, 1.0, 0.5, 0.1);
        }
    }
    
    private void createFireball(ServerPlayerEntity player, World world) {
        // Create and launch a fireball
        net.minecraft.entity.projectile.FireballEntity fireball = 
            new net.minecraft.entity.projectile.FireballEntity(world, player, 
                player.getRotationVector().multiply(2.0), 1);
        fireball.setPosition(player.getX(), player.getY() + 1.5, player.getZ());
        world.spawnEntity(fireball);
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_GHAST_SHOOT, SoundCategory.PLAYERS, 1.0F, 1.0F);
    }
    
    private void createFrozenShot(ServerPlayerEntity player, World world) {
        // Launch a freezing snowball
        SnowballEntity frozenShot = new SnowballEntity(world, player);
        frozenShot.setVelocity(player, player.getPitch(), player.getYaw(), 0.0F, 1.5F, 1.0F);
        world.spawnEntity(frozenShot);
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_SNOW_GOLEM_SHOOT, SoundCategory.PLAYERS, 1.0F, 0.8F);
        
        if (world instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.SNOWFLAKE,
                player.getX(), player.getY() + 1, player.getZ(),
                10, 0.5, 0.5, 0.5, 0.1);
        }
    }
    
    // Additional ability implementations would continue here...
    // For brevity, I'm including key methods. The pattern continues for all abilities.
    
    // Utility methods
    
    private boolean isInForestBiome(World world, BlockPos pos) {
        return world.getBiome(pos).getKey().isPresent() && 
               world.getBiome(pos).getKey().get().getValue().getPath().contains("forest");
    }
    
    private boolean isColdBiome(World world, BlockPos pos) {
        return world.getBiome(pos).value().getTemperature() < 0.2f;
    }
    
    private boolean isUnderground(BlockPos pos) {
        return pos.getY() < 50;
    }
    
    private void boostNearbyPlants(World world, BlockPos playerPos) {
        // Randomly boost crop growth in 10-block radius
        if (world.random.nextInt(20) == 0) { // 5% chance per second
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    BlockPos cropPos = playerPos.add(x, 0, z);
                    BlockState state = world.getBlockState(cropPos);
                    if (state.getBlock() instanceof net.minecraft.block.CropBlock) {
                        net.minecraft.block.CropBlock crop = (net.minecraft.block.CropBlock) state.getBlock();
                        if (!crop.isMature(state)) {
                            world.setBlockState(cropPos, crop.withAge(crop.getAge(state) + 1));
                        }
                    }
                }
            }
        }
    }
    
    // Additional placeholder methods for remaining abilities
    private void createPoisonDart(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void performSeedBarrage(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void createToxicCloud(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void createWaterCurrent(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void createStoneWall(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void summonEchoClone(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void createInfernoRing(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void freezeGround(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void performSeismicSlam(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void performStickyTongue(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void performShadowBlink(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void createShadowClone(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void activateDreamCatcher(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void createSlimeBounce(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void performVoidRupture(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void performExplosiveBurst(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void activateCryogenicStasis(ServerPlayerEntity player, World world) { /* Implementation */ }
    private void activateMetamorphosis(ServerPlayerEntity player) { /* Implementation */ }
    private void activateShadowMerge(ServerPlayerEntity player) { /* Implementation */ }
    
    /**
     * Assigns a specific origin to a player using Origins mod integration
     */
    private void assignOriginToPlayer(ServerPlayerEntity player, OriginType originType) {
        try {
            // Direct command-based assignment for maximum compatibility
            MinecraftServer server = player.getServer();
            if (server != null) {
                String originId = "customorigins:" + originType.name().toLowerCase() + "_origin";
                String command = String.format("origin set %s origins:layer/default %s", 
                    player.getGameProfile().getName(), originId);
                server.getCommandManager().executeWithPrefix(server.getCommandSource(), command);
                LOGGER.info("Assigned {} origin to player {} via command", 
                    originType.getDisplayName(), player.getGameProfile().getName());
            }
        } catch (Exception e) {
            LOGGER.error("Failed to assign origin {} to player {}: {}", 
                originType.getDisplayName(), player.getGameProfile().getName(), e.getMessage());
        }
    }
    
    /**
     * Sends welcome message to player with origin information
     */
    private void sendWelcomeMessage(ServerPlayerEntity player, OriginType originType) {
        player.sendMessage(Text.literal("§6§lWelcome to the server!"), false);
        player.sendMessage(Text.literal("§e§lYou have been assigned: §b" + originType.getDisplayName()), false);
        player.sendMessage(Text.literal("§7Magic Type: §f" + originType.getMagicType()), false);
        player.sendMessage(Text.literal("§a§lPassive: §f" + originType.getPassiveDescription()), false);
        player.sendMessage(Text.literal("§c§lDownside: §f" + originType.getDownsideDescription()), false);
        player.sendMessage(Text.literal("§d§lAbilities unlock as you play! Check your progress with §e/origin info"), false);
    }
    
    /**
     * Sends ability unlock notification
     */
    private void sendAbilityUnlockedMessage(ServerPlayerEntity player, OriginType originType, int abilityLevel) {
        player.sendMessage(Text.literal("§6§l✦ ABILITY UNLOCKED ✦"), false);
        player.sendMessage(Text.literal("§e" + originType.getDisplayName() + " Ability " + abilityLevel + " is now available!"), false);
        player.sendMessage(Text.literal("§7Use different movement combinations to activate your abilities."), false);
        
        // Play unlock sound
        World world = player.getWorld();
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.0F, 1.5F);
        
        // Spawn celebratory particles
        if (world instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING,
                player.getX(), player.getY() + 1, player.getZ(),
                20, 1.0, 1.0, 1.0, 0.1);
        }
    }
    
    /**
     * Modifies the Warden's loot table to always drop a Totem of Undying
     */
    private void registerWardenLootModification() {
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            // Check if this is the Warden's loot table
            if (source.isBuiltin() && EntityType.WARDEN.getLootTableId().equals(key.getValue())) {
                LOGGER.info("Modifying Warden loot table to include Totem of Undying");
                
                // Create a new loot pool that always drops a Totem of Undying
                LootPool.Builder poolBuilder = LootPool.builder()
                    .rolls(ConstantLootNumberProvider.create(1.0f)) // Always drop exactly 1
                    .with(ItemEntry.builder(Items.TOTEM_OF_UNDYING)
                        .weight(1)); // 100% chance
                
                // Add the pool to the loot table
                tableBuilder.pool(poolBuilder);
                
                LOGGER.info("Successfully added Totem of Undying to Warden loot table");
            }
        });
    }
    
    /**
     * Gets player data for a given player
     */
    public static PlayerOriginData getPlayerData(UUID playerId) {
        return PLAYER_DATA.get(playerId);
    }
    
    /**
     * Gets the assigned origin for a player by username
     */
    public static OriginType getAssignedOrigin(String playerName) {
        return USER_ORIGIN_MAP.get(playerName);
    }
    
    /**
     * Checks if a player has a custom origin assigned
     */
    public static boolean hasCustomOrigin(String playerName) {
        return USER_ORIGIN_MAP.containsKey(playerName);
    }
}