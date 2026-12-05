package com.example.pixhack;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

public class PixHackClient implements ClientModInitializer {
    public static final String MOD_ID = "pixhack";

    // --- PIXVAULT-1.8 LIZENZ- & OWNER-SYSTEM (VERSIONSGEBUNDEN AN v1.8.0 + BRUTE-FORCE SCHUTZ) ---
    private static final String LICENSE_SALT = "PixHack#2026$Secret!";
    private static final String LICENSE_HASH = "b287f7d8c7cb9a21674f6629c70cd51d1da5502ea423f901be11f74186849293";
    private static final String OWNER_SALT = "PixHack#Owner2026$Root!";
    private static final String OWNER_HASH = "2a45dff0e3ee8d21de37341a831fcb8ffb1f8151081d585ef4871240c59274df";
    private static String verifiedLicensePlayer = null;
    private static int failedCodeAttempts = 0;
    private static long codeLockoutUntilMs = 0L;
    public static boolean isPremiumUnlocked = false;
    public static boolean isOwnerUnlocked = false;
    public static boolean isRemotelyDisabled = false;

    // --- ECHTES VISUAL X-RAY (NUR PREMIUM) ---
    public static boolean visualXrayEnabled = false;
    private static final Set<Block> XRAY_BLOCKS = Set.of(
        Blocks.ANCIENT_DEBRIS,
        Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
        Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
        Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE,
        Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE,
        Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE,
        Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
        Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE,
        Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE,
        Blocks.NETHER_QUARTZ_ORE,
        Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK, Blocks.GOLD_BLOCK,
        Blocks.IRON_BLOCK, Blocks.NETHERITE_BLOCK, Blocks.GILDED_BLACKSTONE,
        Blocks.SPAWNER, Blocks.TRIAL_SPAWNER, Blocks.VAULT,
        Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.BARREL,
        Blocks.END_PORTAL_FRAME, Blocks.END_PORTAL, Blocks.NETHER_PORTAL,
        Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER,
        Blocks.LAVA, Blocks.WATER
    );

    // --- FREECAM & 48m ERZ-RADAR (NUR PREMIUM) ---
    public static boolean radarEnabled = false;
    public static boolean freecamEnabled = false;
    private static double freecamOriginX, freecamOriginY, freecamOriginZ;
    private static float freecamOriginYaw, freecamOriginPitch;
    public static String premiumActivatedAt = "";
    private static final int RADAR_RADIUS = 48;
    private static int scanSliceX = -RADAR_RADIUS;
    private static int scanBaseX, scanBaseY, scanBaseZ;
    private static BlockPos scanBestOre = null;
    private static String scanBestLabel = null;
    private static double scanBestDistSq = Double.MAX_VALUE;
    private static int scanBestPrio = 99;

    private static String nearestOreText = "§7Scanne 48m Radius...";
    private static BlockPos nearestOrePos = null;

    // --- PVP & SMART KILLAURA EINSTELLUNGEN ---
    public static boolean killAuraEnabled = false;
    public static boolean smartAntiCheatMode = true;
    public static boolean autoShieldBreak = true;
    public static boolean autoSprintEnabled = true;      // Free PvP Update
    public static boolean autoExtinguishEnabled = false; // Premium PvP Update (Wassereimer)
    private static int extinguishState = 0;              // 0 = bereit, 1 = Wasser setzen, 2 = Wasser aufnehmen
    private static int extinguishTimer = 0;
    private static int extinguishCooldown = 0;
    private static int extinguishPrevSlot = -1;
    private static float extinguishPrevPitch = 0.0f;
    public static int critMode = 0;
    public static int killAuraTargetMode = 0;
    public static int killAuraRangeIndex = 0;
    public static final double[] KILLAURA_RANGES = {3.0, 3.2, 3.6, 4.2};

    // --- FLIEGEN EINSTELLUNGEN (ULTRA-STEALTH NUR PREMIUM) ---
    public static boolean flyEnabled = false;
    public static int flyMode = 1;
    public static int flySpeedIndex = 1;
    public static boolean flyNoFall = true;

    private static int randomAttackDelayTicks = 0;
    private static int restoreSlotAfterShieldBreak = -1;
    private static int flyTicks = 0;
    private static int ultraPulseTick = 0;
    private static double noFallLastY = Double.NaN;
    private static double noFallServerDist = 0.0;
    private static int noFallFlyPulse = 0;

    private static final KeyBinding.Category PIXHACK_CATEGORY =
        KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));

    private static KeyBinding openGuiKey;
    private static KeyBinding toggleXrayKey;

    @Override
    public void onInitializeClient() {
        // Lizenz wird beim Spielbeitritt exakt auf den aktuellen Minecraft-Namen geprueft
        PixHackMinigames.init();

        // Client-Befehle: /code, /status (und /satus), /play (yes, no, status, swordking, stop)
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // /code <CODE>
            dispatcher.register(ClientCommandManager.literal("code")
                .then(ClientCommandManager.argument("key", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        String input = StringArgumentType.getString(ctx, "key").trim();
                        redeemCode(input);
                        return 1;
                    })
                )
                .executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(
                            Text.literal("§5[PixHack] §7Nutze: §e/code <DEIN_CODE> §7um Premium freizuschalten."),
                            false
                        );
                    }
                    return 1;
                })
            );

            // OWNER-Befehle: /deaktivieren <@Name|Name|@a> & /aktivieren <@Name|Name|@a> mit Namensvorschlaegen
            dispatcher.register(ClientCommandManager.literal("deaktivieren")
                .then(ClientCommandManager.argument("target", StringArgumentType.greedyString())
                    .suggests((ctx, builder) -> suggestOnlinePlayers(builder))
                    .executes(ctx -> {
                        PixHackMinigames.sendOwnerControl(StringArgumentType.getString(ctx, "target"), true);
                        return 1;
                    })
                )
                .executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(Text.literal("§4[OWNER] §7Nutze: §e/deaktivieren <Name> §7oder §e/deaktivieren @Name"), false);
                    }
                    return 1;
                })
            );

            dispatcher.register(ClientCommandManager.literal("aktivieren")
                .then(ClientCommandManager.argument("target", StringArgumentType.greedyString())
                    .suggests((ctx, builder) -> suggestOnlinePlayers(builder))
                    .executes(ctx -> {
                        PixHackMinigames.sendOwnerControl(StringArgumentType.getString(ctx, "target"), false);
                        return 1;
                    })
                )
                .executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(Text.literal("§4[OWNER] §7Nutze: §e/aktivieren <Name> §7oder §e/aktivieren @Name"), false);
                    }
                    return 1;
                })
            );

            // /games - Listet automatisch alle verfuegbaren Minigames auf
            dispatcher.register(ClientCommandManager.literal("games")
                .executes(ctx -> {
                    printGamesList();
                    return 1;
                })
            );

            // /pix - Easter Egg: Service Modus (Version, Paket, Freischalt-Datum)
            dispatcher.register(ClientCommandManager.literal("pix")
                .executes(ctx -> {
                    printServiceMode();
                    return 1;
                })
            );

            // /status & /satus
            dispatcher.register(ClientCommandManager.literal("status")
                .executes(ctx -> {
                    PixHackMinigames.requestStatus();
                    return 1;
                })
            );
            dispatcher.register(ClientCommandManager.literal("satus")
                .executes(ctx -> {
                    PixHackMinigames.requestStatus();
                    return 1;
                })
            );

            // /play yes | no | status | swordking | stop
            dispatcher.register(ClientCommandManager.literal("play")
                .then(ClientCommandManager.literal("yes").executes(ctx -> {
                    PixHackMinigames.setPlayReady(true);
                    return 1;
                }))
                .then(ClientCommandManager.literal("no").executes(ctx -> {
                    PixHackMinigames.setPlayReady(false);
                    return 1;
                }))
                .then(ClientCommandManager.literal("status").executes(ctx -> {
                    PixHackMinigames.printPlayStatus();
                    return 1;
                }))
                .then(ClientCommandManager.literal("swordking")
                    .then(ClientCommandManager.literal("long").executes(ctx -> {
                        PixHackMinigames.startSwordKing(true);
                        return 1;
                    }))
                    .executes(ctx -> {
                        PixHackMinigames.startSwordKing(false);
                        return 1;
                    })
                )
                .then(ClientCommandManager.literal("schneeballschlacht").executes(ctx -> {
                    PixHackMinigames.startSnowballBattle();
                    return 1;
                }))
                .then(ClientCommandManager.literal("schneeball").executes(ctx -> {
                    PixHackMinigames.startSnowballBattle();
                    return 1;
                }))
                .then(ClientCommandManager.literal("stop").executes(ctx -> {
                    PixHackMinigames.stopMinigame();
                    return 1;
                }))
                .executes(ctx -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null) {
                        client.player.sendMessage(Text.literal("§5§l=== PixHack Minigames (/play) ==="), false);
                        client.player.sendMessage(Text.literal("§e/status §7- Zeigt alle Spieler (mit/ohne Pix Hack)"), false);
                        client.player.sendMessage(Text.literal("§e/play yes §7| §e/play no §7- Mitspielen an/aus"), false);
                        client.player.sendMessage(Text.literal("§e/play status §7- Wer spielt mit?"), false);
                        client.player.sendMessage(Text.literal("§6/play swordking §7- Hostet SwordKing (6 Stufen) §6[PREMIUM]"), false);
                        client.player.sendMessage(Text.literal("§6/play swordking long §7- Hostet SwordKing Long (18 Stufen) §6[PREMIUM]"), false);
                        client.player.sendMessage(Text.literal("§b/play schneeballschlacht §7- Hostet Schneeballschlacht §6[PREMIUM]"), false);
                        client.player.sendMessage(Text.literal("§c/play stop §7- Beendet laufendes Minigame"), false);
                    }
                    return 1;
                })
            );
        });

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.pixhack.menu",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT,
            PIXHACK_CATEGORY
        ));

        toggleXrayKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.pixhack.xray",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            PIXHACK_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PixHackMinigames.tick(client);

            while (openGuiKey.wasPressed()) {
                if (client.player != null) {
                    if (areCheatsBlocked()) {
                        notifyCheatsBlocked();
                    } else {
                        client.setScreen(new PixHackScreen());
                    }
                }
            }

            while (toggleXrayKey.wasPressed()) {
                if (client.player != null) {
                    if (areCheatsBlocked()) {
                        notifyCheatsBlocked();
                    } else {
                        toggleVisualXray();
                    }
                }
            }

            ClientPlayerEntity player = client.player;
            if (player == null || client.world == null || client.interactionManager == null) return;

            String exactPlayerName = player.getName().getString();
            if (!exactPlayerName.equals(verifiedLicensePlayer)) {
                verifiedLicensePlayer = exactPlayerName;
                loadPremiumStateFor(exactPlayerName);
            }

            if (areCheatsBlocked()) {
                if (visualXrayEnabled) {
                    visualXrayEnabled = false;
                    player.removeStatusEffect(StatusEffects.NIGHT_VISION);
                    if (client.worldRenderer != null) client.worldRenderer.reload();
                }
                if (freecamEnabled) {
                    disableFreecam(player);
                }
                if (client.currentScreen instanceof PixHackScreen) {
                    client.setScreen(null);
                }
                killAuraEnabled = false;
                flyEnabled = false;
                radarEnabled = false;
                autoExtinguishEnabled = false;
                extinguishState = 0;
                randomAttackDelayTicks = 0;
                flyTicks = 0;
                ultraPulseTick = 0;
                return;
            }

            if (!isPremiumUnlocked) {
                if (visualXrayEnabled) {
                    visualXrayEnabled = false;
                    if (client.worldRenderer != null) client.worldRenderer.reload();
                }
                if (freecamEnabled) {
                    disableFreecam(player);
                }
                radarEnabled = false;
                autoExtinguishEnabled = false;
                extinguishState = 0;
                if (flyMode == 2) {
                    flyMode = 1;
                }
            }

            if (visualXrayEnabled && !player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, false));
            }

            if (restoreSlotAfterShieldBreak >= 0) {
                switchHotbarSlot(player, restoreSlotAfterShieldBreak);
                restoreSlotAfterShieldBreak = -1;
            }

            if (freecamEnabled && isPremiumUnlocked) {
                handleFreecam(client, player);
            } else {
                // PvP Auto-Sprint (Free)
                if (autoSprintEnabled && client.options.forwardKey.isPressed() && !player.isSneaking() && !player.isUsingItem()) {
                    player.setSprinting(true);
                }

                // PvP Auto-Loeschen mit Wassereimer (Premium)
                if (autoExtinguishEnabled && isPremiumUnlocked) {
                    handleAutoExtinguish(client, player);
                } else {
                    extinguishState = 0;
                }

                if (killAuraEnabled && client.currentScreen == null && !player.isUsingItem() && extinguishState == 0) {
                    handleSmartKillAura(client, player);
                } else {
                    randomAttackDelayTicks = 0;
                }

                if (flyEnabled) {
                    handleFly(client, player);
                } else {
                    flyTicks = 0;
                    ultraPulseTick = 0;
                }
            }

            if (radarEnabled && isPremiumUnlocked) {
                stepOreRadarScan(client, player);
            }

            handleNoFall(client, player);
        });

        // Kompaktes Neon-HUD oben links (inkl. SwordKing Live-Anzeige!)
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "hud"), (drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            ClientPlayerEntity player = client.player;
            if (player == null || client.options.hudHidden) return;

            String tierBadge = isRemotelyDisabled ? "§c§l[DEAKTIVIERT]" : (isOwnerUnlocked ? "§4§l[OWNER]" : (isPremiumUnlocked ? "§6[PREMIUM]" : "§7[FREE]"));
            drawContext.drawTextWithShadow(client.textRenderer, "§5§lPIX§d§lHACK §7v1.8 " + tierBadge, 8, 8, 0xFFFFFFFF);
            int y = 20;

            if (PixHackMinigames.swordKingActive) {
                drawContext.drawTextWithShadow(client.textRenderer, PixHackMinigames.getSelfSwordKingHudLine(), 8, y, 0xFFFFFFFF);
                y += 10;
                String leader = PixHackMinigames.getLeaderSwordKingHudLine();
                if (!leader.isEmpty()) {
                    drawContext.drawTextWithShadow(client.textRenderer, leader, 8, y, 0xFFFFFFFF);
                    y += 12;
                }
            } else if (PixHackMinigames.snowballActive) {
                drawContext.drawTextWithShadow(client.textRenderer, PixHackMinigames.getSnowballHudLine(), 8, y, 0xFFFFFFFF);
                y += 12;
            }

            if (visualXrayEnabled && isPremiumUnlocked) {
                drawContext.drawTextWithShadow(client.textRenderer, "§b• Visual X-Ray §7(Volle Sichtweite)", 8, y, 0xFFFFFFFF);
                y += 10;
            }
            if (freecamEnabled && isPremiumUnlocked) {
                drawContext.drawTextWithShadow(client.textRenderer, "§e• Freecam §7(Aktiv)", 8, y, 0xFFFFFFFF);
                y += 10;
            }
            if (autoExtinguishEnabled && isPremiumUnlocked) {
                drawContext.drawTextWithShadow(client.textRenderer, "§9• Auto-Loeschen §7(Wassereimer)", 8, y, 0xFFFFFFFF);
                y += 10;
            }
            if (killAuraEnabled) {
                String shieldTag = autoShieldBreak ? " §6[ShieldBreak]" : "";
                String stealthTag = smartAntiCheatMode ? " §a[Smart]" : "";
                drawContext.drawTextWithShadow(
                    client.textRenderer,
                    "§c• KillAura §7(" + KILLAURA_RANGES[killAuraRangeIndex] + "m)" + stealthTag + shieldTag,
                    8, y, 0xFFFFFFFF
                );
                y += 10;
            }
            if (flyEnabled) {
                drawContext.drawTextWithShadow(
                    client.textRenderer,
                    "§a• Fliegen §7(" + getFlyModeLabel() + ")",
                    8, y, 0xFFFFFFFF
                );
                y += 10;
            }
            if (radarEnabled && isPremiumUnlocked) {
                String arrow = nearestOrePos != null ? getDirectionArrow(player, nearestOrePos) + " " : "";
                drawContext.drawTextWithShadow(
                    client.textRenderer,
                    "§d[Radar 48m] " + arrow + nearestOreText,
                    8, y + 2, 0xFFFFFFFF
                );
            }
        });
    }

    public static void redeemCode(String input) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        String exactName = player.getName().getString();
        String cleanInput = input.replaceAll("\\s+", "");

        // 0. Pruefung: Geheimer OWNER-Code (auch einloesbar, wenn bereits Premium aktiv ist!)
        String ownerHashed = sha256(OWNER_SALT + cleanInput);
        if (PixVaultCrypto.constantTimeEquals(OWNER_HASH, ownerHashed)) {
            failedCodeAttempts = 0;
            isOwnerUnlocked = true;
            isPremiumUnlocked = true;
            isRemotelyDisabled = false;
            verifiedLicensePlayer = exactName;
            savePremiumState(PixVaultCrypto.BOUND_VERSION + ":OWNER:" + OWNER_HASH);
            player.sendMessage(
                Text.literal("§5§l[PIX HACK] §4§lRANG OWNER AKTIVIERT! §aAlle Premium-Features + §e/deaktivieren @Name §a& §e/aktivieren @Name §afreigeschaltet."),
                false
            );
            return;
        }

        if (isPremiumUnlocked) {
            player.sendMessage(Text.literal("§6[PixHack] §aPremium (v" + PixVaultCrypto.BOUND_VERSION + ") ist fuer §f" + exactName + " §abereits aktiv!"), false);
            return;
        }

        // Brute-Force-Schutz: nach 3 falschen Versuchen 15 Sekunden Sperre
        long now = System.currentTimeMillis();
        if (now < codeLockoutUntilMs) {
            long sec = Math.max(1, (codeLockoutUntilMs - now + 999) / 1000);
            player.sendMessage(Text.literal("§5[PixHack] §cZu viele Fehlversuche! Warte noch §e" + sec + "s§c."), false);
            return;
        }

        // 1. Pruefung: PixVault-1.8 30-Bit Binaercode (exakter Name + exakt Version 1.8.0)
        String expectedBinary = PixVaultCrypto.derive30BitCode(exactName);
        if (!expectedBinary.isEmpty() && PixVaultCrypto.constantTimeEquals(expectedBinary, cleanInput)) {
            failedCodeAttempts = 0;
            isPremiumUnlocked = true;
            verifiedLicensePlayer = exactName;
            savePremiumState(PixVaultCrypto.deriveLicenseFileToken(exactName));
            player.sendMessage(
                Text.literal("§5§l[PIX HACK] §6§lPREMIUM v" + PixVaultCrypto.BOUND_VERSION + " FREIGESCHALTET fuer §f" + exactName + "§6! §aAlle Premium-Features sind jetzt aktiv."),
                false
            );
            return;
        }

        // 2. Pruefung: Geheimer Master-Code (nur v1.8.0 Admin Fallback)
        String hashed = sha256(LICENSE_SALT + cleanInput);
        if (PixVaultCrypto.constantTimeEquals(LICENSE_HASH, hashed)) {
            failedCodeAttempts = 0;
            isPremiumUnlocked = true;
            verifiedLicensePlayer = exactName;
            savePremiumState(PixVaultCrypto.BOUND_VERSION + ":" + LICENSE_HASH);
            player.sendMessage(
                Text.literal("§5§l[PIX HACK] §6§lPREMIUM v" + PixVaultCrypto.BOUND_VERSION + " FREIGESCHALTET (Master)!"),
                false
            );
            return;
        }

        failedCodeAttempts++;
        if (failedCodeAttempts >= 3) {
            failedCodeAttempts = 0;
            codeLockoutUntilMs = now + 15_000L;
            player.sendMessage(
                Text.literal("§5[PixHack] §cUngueltiger PixVault-1.8 Code! 3 Fehlversuche -> 15s Sperre."),
                false
            );
        } else {
            player.sendMessage(
                Text.literal("§5[PixHack] §cUngueltiger Code fuer §f" + exactName + " §c(v" + PixVaultCrypto.BOUND_VERSION + ")! Code muss exakt zu Name & Version passen."),
                false
            );
        }
    }

    public static void notifyPremiumRequired(String featureName) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.sendMessage(
                Text.literal("§5[PixHack] §6" + featureName + " §cist nur mit §6PREMIUM §cverfuegbar! Loese deinen Code mit §e/code <CODE> §cein."),
                true
            );
        }
    }

    private static Path getLicensePath() {
        return FabricLoader.getInstance().getConfigDir().resolve("pixhack_license_v1_8.dat");
    }

    public static void setRemotelyDisabled(boolean disabled, String ownerName) {
        isRemotelyDisabled = disabled;
        MinecraftClient client = MinecraftClient.getInstance();
        if (disabled) {
            killAuraEnabled = false;
            flyEnabled = false;
            radarEnabled = false;
            if (visualXrayEnabled) {
                visualXrayEnabled = false;
                if (client.player != null) client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
                if (client.worldRenderer != null) client.worldRenderer.reload();
            }
            if (client.currentScreen instanceof PixHackScreen) {
                client.setScreen(null);
            }
            if (client.player != null) {
                client.player.sendMessage(Text.literal("§4§l[PIX HACK] §cDein PixHack wurde vom Owner (§f" + ownerName + "§c) deaktiviert!"), false);
            }
        } else {
            if (client.player != null) {
                client.player.sendMessage(Text.literal("§4§l[PIX HACK] §aDein PixHack wurde vom Owner (§f" + ownerName + "§a) wieder aktiviert!"), false);
            }
        }
    }

    public static boolean areCheatsBlocked() {
        return isRemotelyDisabled || PixHackMinigames.isAnyMinigameActive();
    }

    public static void notifyCheatsBlocked() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            if (isRemotelyDisabled) {
                client.player.sendMessage(Text.literal("§4§l[PIX HACK] §cAlle Funktionen wurden vom Owner deaktiviert!"), true);
            } else if (PixHackMinigames.isAnyMinigameActive()) {
                client.player.sendMessage(Text.literal("§6§l[Minigame] §cCheats sind waehrend eines aktiven Spiels deaktiviert!"), true);
            }
        }
    }

    public static void notifyDisabled() {
        notifyCheatsBlocked();
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayers(SuggestionsBuilder builder) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);
        boolean withAt = remaining.startsWith("@");

        if ("@a".startsWith(remaining)) {
            builder.suggest("@a");
        }
        if (handler != null) {
            for (PlayerListEntry entry : handler.getPlayerList()) {
                String name = entry.getProfile().name();
                if (name == null || name.isBlank()) continue;
                String candidate = withAt ? ("@" + name) : name;
                if (candidate.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                    builder.suggest(candidate);
                }
            }
        }
        return builder.buildFuture();
    }

    private static String formatCurrentDateTime() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) + " Uhr";
    }

    private static void loadPremiumStateFor(String exactName) {
        isPremiumUnlocked = false;
        isOwnerUnlocked = false;
        premiumActivatedAt = "";
        try {
            Path p = getLicensePath();
            if (Files.exists(p)) {
                String content = Files.readString(p, StandardCharsets.UTF_8).trim();
                String[] lines = content.split("\\R");
                String savedToken = lines.length > 0 ? lines[0].trim() : "";
                String savedDate = "";
                if (lines.length > 1 && lines[1].trim().startsWith("ACTIVATED:")) {
                    savedDate = lines[1].trim().substring("ACTIVATED:".length()).trim();
                } else {
                    Instant modTime = Files.getLastModifiedTime(p).toInstant();
                    savedDate = LocalDateTime.ofInstant(modTime, ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")) + " Uhr";
                }

                // Strikt an Version 1.8.0 gebunden — in v1.9+ automatisch ungueltig
                if (!savedToken.startsWith(PixVaultCrypto.BOUND_VERSION + ":")) {
                    return;
                }
                String expectedOwnerToken = PixVaultCrypto.BOUND_VERSION + ":OWNER:" + OWNER_HASH;
                if (PixVaultCrypto.constantTimeEquals(expectedOwnerToken, savedToken)) {
                    isOwnerUnlocked = true;
                    isPremiumUnlocked = true;
                    premiumActivatedAt = savedDate;
                    return;
                }
                String expectedAccountToken = PixVaultCrypto.deriveLicenseFileToken(exactName);
                String expectedMasterToken = PixVaultCrypto.BOUND_VERSION + ":" + LICENSE_HASH;
                if (PixVaultCrypto.constantTimeEquals(expectedAccountToken, savedToken)
                    || PixVaultCrypto.constantTimeEquals(expectedMasterToken, savedToken)) {
                    isPremiumUnlocked = true;
                    premiumActivatedAt = savedDate;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void savePremiumState(String token) {
        try {
            premiumActivatedAt = formatCurrentDateTime();
            String payload = token + "\nACTIVATED:" + premiumActivatedAt;
            Files.writeString(getLicensePath(), payload, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static void printGamesList() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return;
        player.sendMessage(Text.literal("§5§l=== PIX HACK Minigames (/games) ==="), false);
        player.sendMessage(Text.literal("§61. SwordKing (Normal - 6 Stufen) §7→ §b/play swordking §6[PREMIUM-Host]"), false);
        player.sendMessage(Text.literal("   §7Holz bis Netherit | Ziel: §6100 Netherit-Bloecke §7| 4s Eisen & 15s Brot"), false);
        player.sendMessage(Text.literal("§62. SwordKing Long (18 Stufen) §7→ §b/play swordking long §6[PREMIUM-Host]"), false);
        player.sendMessage(Text.literal("   §7Je 2 Zwischenstufen (Schaerfe II / IV + Feuer) | Ziel: §6OP-Goldapfel"), false);
        player.sendMessage(Text.literal("§b3. Schneeballschlacht §7→ §b/play schneeballschlacht §6[PREMIUM-Host]"), false);
        player.sendMessage(Text.literal("   §76 Stacks Schneebaelle (§c2 Herzen/Treffer§7), 2 Goldaepfel, 6 Steak | Tod = Verloren"), false);
        player.sendMessage(Text.literal("§7Lobby-Befehle: §e/status §7| §e/play yes §7| §e/play no §7| §e/play status §7| §c/play stop"), false);
    }

    public static void printServiceMode() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        String exactName = player.getName().getString();
        String paket = isOwnerUnlocked ? "§4§lOWNER §7(inkl. §6PREMIUM§7)" : (isPremiumUnlocked ? "§6§lPREMIUM" : "§7FREE");

        player.sendMessage(Text.literal("§5§l=== PIX HACK [SERVICE MODUS] ==="), false);
        player.sendMessage(Text.literal("§7• Version: §fPIX HACK v" + PixVaultCrypto.BOUND_VERSION + " §7(Minecraft 1.21.11 Fabric)"), false);
        player.sendMessage(Text.literal("§7• Account: §f" + exactName), false);
        player.sendMessage(Text.literal("§7• Paket: " + paket), false);
        if (isPremiumUnlocked) {
            String when = (premiumActivatedAt != null && !premiumActivatedAt.isEmpty()) ? premiumActivatedAt : "Unbekannt";
            player.sendMessage(Text.literal("§7• Freigeschaltet am: §a" + when), false);
        } else {
            player.sendMessage(Text.literal("§7• Freischaltung: §eNoch kein Premium §7(/code <CODE>)"), false);
        }
        player.sendMessage(Text.literal("§7• Lizenz-System: §dPixVault-1.8 §a(Aktiv)"), false);
    }

    // =====================================================
    // FREECAM (PREMIUM — ERSETZT OP-SUCHT FILTER)
    // =====================================================
    public static void toggleFreecam() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("Freecam");
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        if (!freecamEnabled) {
            freecamOriginX = player.getX();
            freecamOriginY = player.getY();
            freecamOriginZ = player.getZ();
            freecamOriginYaw = player.getYaw();
            freecamOriginPitch = player.getPitch();
            freecamEnabled = true;
            player.noClip = true;
            player.setVelocity(0.0, 0.0, 0.0);
            player.sendMessage(Text.literal("§5[PixHack] §eFreecam aktiviert! §7Dein Koerper bleibt sicher am Startpunkt."), true);
        } else {
            disableFreecam(player);
            player.sendMessage(Text.literal("§5[PixHack] §7Freecam deaktiviert."), true);
        }
    }

    public static void disableFreecam(ClientPlayerEntity player) {
        freecamEnabled = false;
        if (player != null) {
            player.noClip = false;
            player.setVelocity(0.0, 0.0, 0.0);
            player.setPosition(freecamOriginX, freecamOriginY, freecamOriginZ);
            player.setYaw(freecamOriginYaw);
            player.setPitch(freecamOriginPitch);
            player.fallDistance = 0.0f;
        }
    }

    private static void handleFreecam(MinecraftClient client, ClientPlayerEntity player) {
        player.noClip = true;
        player.fallDistance = 0.0f;

        double forward = 0.0;
        double strafe = 0.0;
        if (client.options.forwardKey.isPressed()) forward += 1.0;
        if (client.options.backKey.isPressed()) forward -= 1.0;
        if (client.options.leftKey.isPressed()) strafe += 1.0;
        if (client.options.rightKey.isPressed()) strafe -= 1.0;

        double len = Math.hypot(forward, strafe);
        if (len > 0.0) {
            forward /= len;
            strafe /= len;
        }

        double speed = 0.72;
        double vy = 0.0;
        if (client.options.jumpKey.isPressed()) vy = speed;
        else if (client.options.sneakKey.isPressed()) vy = -speed;

        float yawRad = (float) Math.toRadians(player.getYaw());
        double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * speed;
        double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * speed;
        player.setVelocity(vx, vy, vz);
    }

    // =====================================================
    // PVP AUTO-LOESCHEN MIT WASSEREIMER (PREMIUM)
    // =====================================================
    public static void toggleAutoExtinguish() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("Auto-Loeschen (Wassereimer)");
            return;
        }
        autoExtinguishEnabled = !autoExtinguishEnabled;
        if (!autoExtinguishEnabled) {
            extinguishState = 0;
        }
    }

    private static int findWaterBucketInHotbar(ClientPlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isOf(Items.WATER_BUCKET)) {
                return i;
            }
        }
        return -1;
    }

    private static void handleAutoExtinguish(MinecraftClient client, ClientPlayerEntity player) {
        if (client.interactionManager == null) return;

        if (extinguishCooldown > 0) {
            extinguishCooldown--;
        }

        if (extinguishState == 0) {
            if (extinguishCooldown > 0) return;
            if (!player.isOnFire() || player.isTouchingWater() || !player.isOnGround()) return;

            int waterSlot = findWaterBucketInHotbar(player);
            if (waterSlot < 0) return;

            extinguishPrevSlot = player.getInventory().getSelectedSlot();
            extinguishPrevPitch = player.getPitch();
            switchHotbarSlot(player, waterSlot);
            player.setPitch(90.0f);
            extinguishState = 1;
            extinguishTimer = 1;
            return;
        }

        if (extinguishTimer > 0) {
            player.setPitch(90.0f);
            extinguishTimer--;
            return;
        }

        if (extinguishState == 1) {
            // Wasser unter die Fuesse setzen
            player.setPitch(90.0f);
            if (player.getMainHandStack().isOf(Items.WATER_BUCKET)) {
                client.interactionManager.interactItem(player, Hand.MAIN_HAND);
                player.swingHand(Hand.MAIN_HAND);
            }
            extinguishState = 2;
            extinguishTimer = 5; // 250ms warten, bis Feuer sicher aus ist
        } else if (extinguishState == 2) {
            // Wasser sofort wieder mit dem Eimer aufnehmen & vorherige Waffe zurueckholen
            player.setPitch(90.0f);
            if (player.getMainHandStack().isOf(Items.BUCKET)) {
                client.interactionManager.interactItem(player, Hand.MAIN_HAND);
                player.swingHand(Hand.MAIN_HAND);
            }
            player.setPitch(extinguishPrevPitch);
            if (extinguishPrevSlot >= 0) {
                switchHotbarSlot(player, extinguishPrevSlot);
            }
            extinguishState = 0;
            extinguishPrevSlot = -1;
            extinguishCooldown = 25;
        }
    }

    private static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean isXrayVisibleBlock(Block block) {
        return XRAY_BLOCKS.contains(block);
    }

    public static void toggleVisualXray() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("Visual X-Ray");
            return;
        }
        visualXrayEnabled = !visualXrayEnabled;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            if (visualXrayEnabled) {
                client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, false));
            } else {
                client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
        }
        if (client.worldRenderer != null) {
            client.worldRenderer.reload();
        }
    }

    public static void toggleRadar() {
        if (!isPremiumUnlocked) {
            notifyPremiumRequired("48m X-Ray Radar");
            return;
        }
        radarEnabled = !radarEnabled;
    }

    public static void cycleFlyMode() {
        int next = (flyMode + 1) % 3;
        if (next == 2 && !isPremiumUnlocked) {
            notifyPremiumRequired("Ultra-Stealth Fliegen");
            next = 0;
        }
        flyMode = next;
    }

    private static void stepOreRadarScan(MinecraftClient client, ClientPlayerEntity player) {
        if (client.world == null) return;

        if (scanSliceX == -RADAR_RADIUS) {
            BlockPos center = player.getBlockPos();
            scanBaseX = center.getX();
            scanBaseY = center.getY();
            scanBaseZ = center.getZ();
            scanBestOre = null;
            scanBestLabel = null;
            scanBestDistSq = Double.MAX_VALUE;
            scanBestPrio = 99;
        }

        BlockPos.Mutable mutable = new BlockPos.Mutable();
        int slicesPerTick = 4;
        for (int s = 0; s < slicesPerTick && scanSliceX <= RADAR_RADIUS; s++, scanSliceX++) {
            int dx = scanSliceX;
            for (int dz = -RADAR_RADIUS; dz <= RADAR_RADIUS; dz++) {
                for (int dy = -24; dy <= 24; dy++) {
                    int y = scanBaseY + dy;
                    if (y < -64 || y > 320) continue;
                    mutable.set(scanBaseX + dx, y, scanBaseZ + dz);
                    Block block = client.world.getBlockState(mutable).getBlock();

                    int prio = getOrePriority(block);
                    if (prio == 99) continue;

                    // Alle Erze im 48m Radius erfassen

                    double distSq = dx * dx + dy * dy + dz * dz;
                    if (prio < scanBestPrio || (prio == scanBestPrio && distSq < scanBestDistSq)) {
                        scanBestPrio = prio;
                        scanBestDistSq = distSq;
                        scanBestOre = mutable.toImmutable();
                        scanBestLabel = getOreLabel(block);
                    }
                }
            }
        }

        if (scanSliceX > RADAR_RADIUS) {
            scanSliceX = -RADAR_RADIUS;
            if (scanBestOre != null) {
                nearestOrePos = scanBestOre;
                int dist = (int) Math.sqrt(scanBestDistSq);
                nearestOreText = String.format("%s §f(%dm | %d, %d, %d)",
                    scanBestLabel, dist, scanBestOre.getX(), scanBestOre.getY(), scanBestOre.getZ());
            } else {
                nearestOrePos = null;
                nearestOreText = "§7Kein Erz (48m)";
            }
        }
    }

    private static boolean isRealExposedBlock(MinecraftClient client, BlockPos pos) {
        if (client.world == null) return true;
        BlockPos.Mutable check = new BlockPos.Mutable();
        for (Direction dir : Direction.values()) {
            check.set(pos, dir);
            BlockState neighbor = client.world.getBlockState(check);
            if (neighbor.isAir()
                || neighbor.getBlock() == Blocks.WATER
                || neighbor.getBlock() == Blocks.LAVA
                || !neighbor.isOpaqueFullCube()) {
                return true;
            }
        }
        return false;
    }

    private static int getOrePriority(Block b) {
        if (b == Blocks.ANCIENT_DEBRIS) return 1;
        if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE) return 2;
        if (b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE) return 3;
        if (b == Blocks.SPAWNER) return 4;
        if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE) return 5;
        if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST) return 6;
        return 99;
    }

    private static String getOreLabel(Block b) {
        if (b == Blocks.ANCIENT_DEBRIS) return "§4Netherit";
        if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE) return "§bDiamant";
        if (b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE) return "§aSmaragd";
        if (b == Blocks.SPAWNER) return "§dSpawner";
        if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE) return "§6Gold";
        if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST) return "§eKiste";
        return "§fErz";
    }

    private static String getDirectionArrow(ClientPlayerEntity player, BlockPos target) {
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        double rel = MathHelper.wrapDegrees(targetYaw - player.getYaw());

        if (rel >= -22.5 && rel < 22.5) return "§a↑";
        if (rel >= 22.5 && rel < 67.5) return "§a↗";
        if (rel >= 67.5 && rel < 112.5) return "§e→";
        if (rel >= 112.5 && rel < 157.5) return "§c↘";
        if (rel >= 157.5 || rel < -157.5) return "§c↓";
        if (rel >= -157.5 && rel < -112.5) return "§c↙";
        if (rel >= -112.5 && rel < -67.5) return "§e←";
        return "§a↖";
    }

    private static void handleSmartKillAura(MinecraftClient client, ClientPlayerEntity player) {
        double maxRange = KILLAURA_RANGES[killAuraRangeIndex];
        LivingEntity target = findSmartTarget(client, player, maxRange, killAuraTargetMode, smartAntiCheatMode);
        if (target == null) return;

        float smooth = smartAntiCheatMode ? 0.32f : 0.85f;
        float jitter = smartAntiCheatMode ? 0.65f : 0.0f;
        aimHumanizedAt(player, target, smooth, jitter);

        if (smartAntiCheatMode && getYawAngleTo(player, target) > 22.0f) {
            return;
        }

        if (autoShieldBreak && target.isBlocking()) {
            int axeSlot = findAxeInHotbar(player);
            if (axeSlot >= 0) {
                int currentSlot = player.getInventory().getSelectedSlot();
                if (currentSlot != axeSlot) {
                    restoreSlotAfterShieldBreak = currentSlot;
                    switchHotbarSlot(player, axeSlot);
                }
                client.interactionManager.attackEntity(player, target);
                player.swingHand(Hand.MAIN_HAND);
                return;
            }
        }

        if (randomAttackDelayTicks > 0) {
            randomAttackDelayTicks--;
            return;
        }

        if (player.getAttackCooldownProgress(0.0f) >= 1.0f) {
            if (critMode == 1 && !player.isOnGround() && player.getVelocity().y >= 0.0) {
                return;
            }
            if (critMode == 2) {
                sendCriticalPackets(player);
            }

            client.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);

            if (smartAntiCheatMode) {
                randomAttackDelayTicks = ThreadLocalRandom.current().nextInt(0, 3);
            }
        }
    }

    private static LivingEntity findSmartTarget(MinecraftClient client, ClientPlayerEntity player, double maxRange, int mode, boolean requireLos) {
        if (client.world == null) return null;
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;

        for (Entity entity : client.world.getEntities()) {
            if (entity instanceof LivingEntity living && living != player && living.isAlive()) {
                if (mode == 1 && !(living instanceof PlayerEntity)) continue;
                if (mode == 2 && (living instanceof PlayerEntity)) continue;

                double dist = player.distanceTo(living);
                if (dist > maxRange) continue;
                if (requireLos && !player.canSee(living)) continue;

                double score = dist + (living.getHealth() * 0.12);
                if (living.isBlocking() && autoShieldBreak) {
                    score -= 1.0;
                }
                if (score < bestScore) {
                    bestScore = score;
                    best = living;
                }
            }
        }
        return best;
    }

    private static int findAxeInHotbar(ClientPlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isIn(ItemTags.AXES)) {
                return i;
            }
        }
        return -1;
    }

    private static void switchHotbarSlot(ClientPlayerEntity player, int slot) {
        if (slot < 0 || slot > 8) return;
        player.getInventory().setSelectedSlot(slot);
        player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
    }

    private static void aimHumanizedAt(ClientPlayerEntity player, LivingEntity target, float smooth, float jitter) {
        double dx = target.getX() - player.getX();
        double dy = (target.getY() + target.getHeight() * 0.62) - player.getEyeY();
        double dz = target.getZ() - player.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizDist));

        if (jitter > 0.0f) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            targetYaw += (float) ((rng.nextDouble() - 0.5) * jitter * 2.0);
            targetPitch += (float) ((rng.nextDouble() - 0.5) * jitter * 1.4);
        }

        float yawDiff = MathHelper.wrapDegrees(targetYaw - player.getYaw());
        float pitchDiff = targetPitch - player.getPitch();

        float maxStep = smartAntiCheatMode ? 24.0f : 90.0f;
        float yawStep = MathHelper.clamp(yawDiff * smooth, -maxStep, maxStep);
        float pitchStep = MathHelper.clamp(pitchDiff * smooth, -maxStep, maxStep);

        player.setYaw(player.getYaw() + yawStep);
        player.setPitch(MathHelper.clamp(player.getPitch() + pitchStep, -90.0f, 90.0f));
    }

    private static float getYawAngleTo(ClientPlayerEntity player, LivingEntity target) {
        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        return Math.abs(MathHelper.wrapDegrees(targetYaw - player.getYaw()));
    }

    private static void handleNoFall(MinecraftClient client, ClientPlayerEntity player) {
        if (freecamEnabled || player.isCreative() || player.isSpectator() || player.isTouchingWater() || player.isClimbing()) {
            noFallLastY = player.getY();
            noFallServerDist = 0.0;
            noFallFlyPulse = 0;
            return;
        }

        double currentY = player.getY();
        if (Double.isNaN(noFallLastY)) {
            noFallLastY = currentY;
        }

        if (player.isOnGround()) {
            noFallServerDist = 0.0;
            noFallFlyPulse = 0;
        } else if (currentY < noFallLastY) {
            noFallServerDist += (noFallLastY - currentY);
        }
        noFallLastY = currentY;

        if (!flyNoFall || player.networkHandler == null) {
            return;
        }

        // 1. Waehrend aktivem Fliegen: Server-Falldistanz laufend unter 3.0 Bloecken auf 0 zuruecksetzen
        if (flyEnabled && !player.isOnGround()) {
            noFallFlyPulse++;
            boolean descending = player.getVelocity().y < -0.02;
            if (noFallServerDist >= 1.4 || (descending && noFallFlyPulse >= 4) || noFallFlyPulse >= 12) {
                player.networkHandler.sendPacket(
                    new PlayerMoveC2SPacket.PositionAndOnGround(player.getX(), currentY, player.getZ(), true, false)
                );
                player.networkHandler.sendPacket(new PlayerMoveC2SPacket.OnGroundOnly(true, false));
                noFallServerDist = 0.0;
                noFallFlyPulse = 0;
                player.fallDistance = 0.0f;
            }
            return;
        }

        // 2. Normales Fallen oder nach dem Abschalten von Fliegen
        if (!player.isOnGround() && (player.fallDistance > 2.0f || noFallServerDist >= 2.0)) {
            player.networkHandler.sendPacket(
                new PlayerMoveC2SPacket.PositionAndOnGround(player.getX(), currentY, player.getZ(), true, false)
            );
            player.networkHandler.sendPacket(new PlayerMoveC2SPacket.OnGroundOnly(true, false));
            noFallServerDist = 0.0;
            player.fallDistance = 0.0f;
        }
    }

    private static void handleFly(MinecraftClient client, ClientPlayerEntity player) {
        int activeMode = (flyMode == 2 && !isPremiumUnlocked) ? 1 : flyMode;

        double forward = 0.0;
        double strafe = 0.0;
        if (client.options.forwardKey.isPressed()) forward += 1.0;
        if (client.options.backKey.isPressed()) forward -= 1.0;
        if (client.options.leftKey.isPressed()) strafe += 1.0;
        if (client.options.rightKey.isPressed()) strafe -= 1.0;

        double len = Math.hypot(forward, strafe);
        if (len > 0.0) {
            forward /= len;
            strafe /= len;
        }

        float yawRad = (float) Math.toRadians(player.getYaw());

        if (activeMode == 0) {
            double speed = switch (flySpeedIndex) {
                case 0 -> 0.45;
                case 2 -> 1.10;
                default -> 0.75;
            };
            double vy = 0.0;
            if (client.options.jumpKey.isPressed()) vy = speed;
            else if (client.options.sneakKey.isPressed()) vy = -speed;

            double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * speed;
            double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * speed;
            player.setVelocity(vx, vy, vz);
            player.fallDistance = 0.0f;
        } else if (activeMode == 1) {
            double speed = switch (flySpeedIndex) {
                case 0 -> 0.26;
                case 2 -> 0.44;
                default -> 0.34;
            };
            double vy = 0.0;
            if (client.options.jumpKey.isPressed()) vy = speed * 0.9;
            else if (client.options.sneakKey.isPressed()) vy = -speed * 0.9;

            flyTicks++;
            if (!player.isOnGround() && flyTicks >= 16) {
                flyTicks = 0;
                vy = -0.045;
            }

            double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * speed;
            double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * speed;
            player.setVelocity(vx, vy, vz);
            player.fallDistance = 0.0f;
        } else {
            double horizSpeed = switch (flySpeedIndex) {
                case 0 -> 0.19;
                case 2 -> 0.28;
                default -> 0.23;
            };
            double vy;
            ultraPulseTick++;

            if (client.options.jumpKey.isPressed()) {
                vy = (ultraPulseTick % 4 == 0) ? -0.032 : 0.20;
            } else if (client.options.sneakKey.isPressed()) {
                vy = -0.22;
            } else {
                vy = (ultraPulseTick % 8 == 0) ? -0.038 : -0.002;
            }

            double vx = (-Math.sin(yawRad) * forward + Math.cos(yawRad) * strafe) * horizSpeed;
            double vz = (Math.cos(yawRad) * forward + Math.sin(yawRad) * strafe) * horizSpeed;
            player.setVelocity(vx, vy, vz);

            flyTicks++;
            if (!player.isOnGround() && flyTicks >= 12) {
                flyTicks = 0;
                double x = player.getX();
                double y = player.getY();
                double z = player.getZ();
                if (client.world != null && client.world.isAir(player.getBlockPos().down())) {
                    player.networkHandler.sendPacket(
                        new PlayerMoveC2SPacket.PositionAndOnGround(x, y - 0.035, z, flyNoFall, false)
                    );
                }
            }
            player.fallDistance = 0.0f;
        }
    }

    public static void sendCriticalPackets(ClientPlayerEntity player) {
        if (!player.isOnGround() || player.hasVehicle() || player.isTouchingWater() || player.isClimbing()) return;
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y + 0.0625, z, false, false));
        player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y + 0.011, z, false, false));
        player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, false, false));
    }

    public static String getCritModeLabel() {
        return switch (critMode) {
            case 1 -> "Legit-Fall";
            case 2 -> "Packet (+50%)";
            default -> "Aus (Sicher)";
        };
    }

    public static String getTargetModeLabel() {
        return switch (killAuraTargetMode) {
            case 1 -> "Spieler";
            case 2 -> "Mobs";
            default -> "Alle";
        };
    }

    public static String getFlyModeLabel() {
        return switch (flyMode) {
            case 0 -> "Normal";
            case 2 -> isPremiumUnlocked ? "§6Ultra-Stealth" : "§7Gesperrt";
            default -> "PaperMC";
        };
    }

    public static String getFlySpeedLabel() {
        return switch (flySpeedIndex) {
            case 0 -> "Langsam";
            case 2 -> "Schnell";
            default -> "Mittel";
        };
    }
}
