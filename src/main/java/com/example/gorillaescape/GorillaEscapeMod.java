package com.example.gorillaescape;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.*;

public class GorillaEscapeMod implements ModInitializer {
    private static final Set<UUID> MONSTERS = new HashSet<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("gorilla")
                    .then(CommandManager.literal("map")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                buildCanopyRuins(player.getServerWorld(), player.getBlockPos());
                                player.sendMessage(Text.literal("§aZbudowano mapę: canopy_ruins"), false);
                                return 1;
                            })
                            .then(CommandManager.argument("name", StringArgumentType.word()).executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                String name = StringArgumentType.getString(ctx, "name").toLowerCase(Locale.ROOT);
                                if ("temple".equals(name)) {
                                    buildAncientTemple(player.getServerWorld(), player.getBlockPos());
                                    player.sendMessage(Text.literal("§aZbudowano mapę: temple"), false);
                                } else {
                                    buildCanopyRuins(player.getServerWorld(), player.getBlockPos());
                                    player.sendMessage(Text.literal("§aZbudowano mapę: canopy_ruins"), false);
                                }
                                return 1;
                            })))
                    .then(CommandManager.literal("start")
                            .executes(ctx -> startRound(ctx.getSource().getServer(), "classic"))
                            .then(CommandManager.argument("mode", StringArgumentType.word())
                                    .executes(ctx -> startRound(ctx.getSource().getServer(), StringArgumentType.getString(ctx, "mode")))))
            );
        });
    }

    private int startRound(MinecraftServer server, String mode) {
        List<ServerPlayerEntity> players = new ArrayList<>(server.getPlayerManager().getPlayerList());
        if (players.isEmpty()) {
            return 0;
        }
        MONSTERS.clear();
        Collections.shuffle(players);
        int monsterCount = "blitz".equalsIgnoreCase(mode) ? Math.min(2, players.size()) : 1;
        for (int i = 0; i < players.size(); i++) {
            ServerPlayerEntity p = players.get(i);
            boolean isMonster = i < monsterCount;
            p.clearStatusEffects();
            if (isMonster) {
                MONSTERS.add(p.getUuid());
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20 * 120, 1, false, false, true));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 20 * 120, 1, false, false, true));
                p.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new ItemStack(Items.RED_CONCRETE));
                p.sendMessage(Text.literal("§cWylosowano Cię jako potwora (" + mode + ")!"), false);
            } else {
                p.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new ItemStack(Items.BROWN_CONCRETE));
                p.sendMessage(Text.literal("§bUciekaj! Tryb: " + mode), false);
            }
        }
        return 1;
    }

    private void clearArea(ServerWorld world, BlockPos origin, int r, int height) {
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                for (int y = 0; y <= height; y++) {
                    world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState());
                }
            }
        }
    }

    private void buildCanopyRuins(ServerWorld world, BlockPos origin) {
        int r = 22;
        clearArea(world, origin, r + 1, 14);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double dist = Math.sqrt(x * x + z * z);
                boolean rim = dist >= r - 1.5 && dist <= r + 0.5;
                if (rim) {
                    int wallH = (Math.abs(x + z) % 3 == 0) ? 5 : 4;
                    for (int y = 0; y <= wallH; y++) {
                        world.setBlockState(origin.add(x, y, z), (y % 2 == 0) ? Blocks.MOSSY_COBBLESTONE.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState());
                    }
                    if (Math.abs(x) % 7 == 0 && Math.abs(z) % 7 == 0) {
                        world.setBlockState(origin.add(x, wallH + 1, z), Blocks.LANTERN.getDefaultState());
                    }
                } else if (dist <= r) {
                    boolean path = Math.abs(x) <= 2 || Math.abs(z) <= 2;
                    world.setBlockState(origin.add(x, -1, z), path ? Blocks.COARSE_DIRT.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState());
                }
            }
        }

        // Centralna wieża ruin + mostki do platform
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                world.setBlockState(origin.add(x, 0, z), Blocks.CHISELED_STONE_BRICKS.getDefaultState());
                if (Math.abs(x) == 4 || Math.abs(z) == 4) {
                    if (!(x == 0 || z == 0)) {
                        for (int y = 1; y <= 4; y++) {
                            world.setBlockState(origin.add(x, y, z), Blocks.MOSSY_STONE_BRICKS.getDefaultState());
                        }
                    }
                }
            }
        }

        // Cztery platformy w koronach drzew z pniami i liśćmi
        int[][] spots = {{-12, -12}, {12, -12}, {-12, 12}, {12, 12}};
        for (int[] s : spots) {
            int cx = s[0];
            int cz = s[1];
            for (int y = 0; y <= 6; y++) {
                world.setBlockState(origin.add(cx, y, cz), Blocks.JUNGLE_LOG.getDefaultState());
            }
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    world.setBlockState(origin.add(cx + dx, 5, cz + dz), Blocks.SPRUCE_PLANKS.getDefaultState());
                    if (Math.abs(dx) == 3 || Math.abs(dz) == 3) {
                        world.setBlockState(origin.add(cx + dx, 6, cz + dz), Blocks.SPRUCE_FENCE.getDefaultState());
                    }
                    if (dx * dx + dz * dz <= 10) {
                        world.setBlockState(origin.add(cx + dx, 9, cz + dz), Blocks.JUNGLE_LEAVES.getDefaultState());
                    }
                }
            }
            world.setBlockState(origin.add(cx, 6, cz), Blocks.LANTERN.getDefaultState());
        }
    }

    private void buildAncientTemple(ServerWorld world, BlockPos origin) {
        int r = 24;
        clearArea(world, origin, r + 1, 15);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                boolean border = Math.abs(x) == r || Math.abs(z) == r;
                if (border) {
                    for (int y = 0; y <= 4; y++) {
                        world.setBlockState(origin.add(x, y, z), Blocks.DEEPSLATE_BRICKS.getDefaultState());
                    }
                } else {
                    boolean ring = (Math.max(Math.abs(x), Math.abs(z)) % 8 == 0);
                    world.setBlockState(origin.add(x, -1, z), ring ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : Blocks.DEEPSLATE_TILES.getDefaultState());
                }
            }
        }

        // Schodkowa piramida / ołtarz na środku z przejściami
        for (int step = 0; step < 3; step++) {
            int size = 10 - step * 3;
            int y = step;
            for (int x = -size; x <= size; x++) {
                for (int z = -size; z <= size; z++) {
                    boolean passage = (step == 0 && (Math.abs(x) <= 1 || Math.abs(z) <= 1));
                    if (!passage) {
                        world.setBlockState(origin.add(x, y, z), Blocks.STONE_BRICKS.getDefaultState());
                    }
                }
            }
        }
        world.setBlockState(origin.add(0, 3, 0), Blocks.SOUL_LANTERN.getDefaultState());

        // Filary i kładki na wysokości y = 5
        int[][] pillars = {{-14, 0}, {14, 0}, {0, -14}, {0, 14}};
        for (int[] p : pillars) {
            for (int y = 0; y <= 6; y++) {
                world.setBlockState(origin.add(p[0], y, p[1]), Blocks.CHISELED_DEEPSLATE.getDefaultState());
            }
            world.setBlockState(origin.add(p[0], 7, p[1]), Blocks.SOUL_LANTERN.getDefaultState());
        }
        for (int i = -14; i <= 14; i++) {
            if (Math.abs(i) > 2) {
                world.setBlockState(origin.add(i, 5, 0), Blocks.DARK_OAK_SLAB.getDefaultState());
                world.setBlockState(origin.add(0, 5, i), Blocks.DARK_OAK_SLAB.getDefaultState());
            }
        }
    }
}
