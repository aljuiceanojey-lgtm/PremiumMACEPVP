package dev.macebot;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.client.MinecraftClient;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;

import net.minecraft.entity.mob.ZombieEntity;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import net.minecraft.server.MinecraftServer;

import net.minecraft.server.network.ServerPlayerEntity;

import net.minecraft.server.world.ServerWorld;

import net.minecraft.text.Text;

import java.util.UUID;

public class PracticeBot {

    private static ZombieEntity practiceZombie;

    public static void register() {

        ClientCommandRegistrationCallback.EVENT
            .register((dispatcher, registryAccess) -> {

                dispatcher.register(

                    ClientCommandManager.literal("spawn")

                    .then(

                        ClientCommandManager.literal(
                            "practice"
                        )

                        .then(

                            ClientCommandManager.literal(
                                "bot"
                            )

                            .executes(context -> {

                                spawn();

                                return 1;
                            })
                        )
                    )
                );

                dispatcher.register(

                    ClientCommandManager.literal("remove")

                    .then(

                        ClientCommandManager.literal(
                            "practice"
                        )

                        .then(

                            ClientCommandManager.literal(
                                "bot"
                            )

                            .executes(context -> {

                                remove();

                                return 1;
                            })
                        )
                    )
                );
            });

        ServerTickEvents.END_SERVER_TICK.register(

            PracticeBot::tick
        );

        ServerLivingEntityEvents.ALLOW_DEATH.register(

            (entity, damageSource, damageAmount) -> {

                if (entity == practiceZombie &&
                    practiceZombie != null) {

                    practiceZombie.setHealth(

                        practiceZombie.getMaxHealth()
                    );

                    giveTotem(practiceZombie);

                    return false;
                }

                return true;
            }
        );

        ServerLifecycleEvents.SERVER_STOPPING.register(

            server -> {

                if (practiceZombie != null) {

                    practiceZombie.discard();

                    practiceZombie = null;
                }
            }
        );
    }

    private static void spawn() {

        MinecraftClient mc =
            MinecraftClient.getInstance();

        if (mc.player == null) {

            return;
        }

        MinecraftServer server = mc.getServer();

        if (server == null) {

            message(
                "§cPractice bot is single-player only."
            );

            return;
        }

        UUID playerId = mc.player.getUuid();

        server.execute(() -> {

            ServerPlayerEntity player =

                server.getPlayerManager()
                    .getPlayer(playerId);

            if (player == null) {

                return;
            }

            ServerWorld world = null;

            for (ServerWorld candidate :
                server.getWorlds()) {

                if (candidate.getEntity(
                    playerId
                ) == player) {

                    world = candidate;

                    break;
                }
            }

            if (world == null) {

                message("§cWorld not found.");

                return;
            }

            ZombieEntity zombie =

                EntityType.ZOMBIE.create(

                    world,

                    SpawnReason.COMMAND
                );

            if (zombie == null) {

                message("§cCould not create zombie.");

                return;
            }

            double yaw = Math.toRadians(

                player.getYaw()
            );

            double x = player.getX()

                - Math.sin(yaw) * 5.0;

            double z = player.getZ()

                + Math.cos(yaw) * 5.0;

            zombie.setPosition(

                x,

                player.getY(),

                z
            );

            if (!world.isSpaceEmpty(zombie)) {

                message(

                    "§cNot enough room in front of you."
                );

                return;
            }

            if (practiceZombie != null) {

                practiceZombie.discard();

                practiceZombie = null;
            }

            zombie.setCustomName(

                Text.literal(

                    "§d§lPRACTICE BOT §6[IMMORTAL]"
                )
            );

            zombie.setCustomNameVisible(true);

            zombie.setPersistent();

            zombie.setAiDisabled(true);

            giveArmor(zombie);

            giveTotem(zombie);

            zombie.setHealth(

                zombie.getMaxHealth()
            );

            if (world.spawnEntity(zombie)) {

                practiceZombie = zombie;

                message(

                    "§aPractice Bot spawned!"
                );

                message(

                    "§7Full Netherite + Infinite Totems"
                );

            } else {

                message(

                    "§cCould not spawn practice bot."
                );
            }
        });
    }

    private static void giveArmor(
        ZombieEntity zombie
    ) {

        zombie.equipStack(

            EquipmentSlot.HEAD,

            new ItemStack(
                Items.NETHERITE_HELMET
            )
        );

        zombie.equipStack(

            EquipmentSlot.CHEST,

            new ItemStack(
                Items.NETHERITE_CHESTPLATE
            )
        );

        zombie.equipStack(

            EquipmentSlot.LEGS,

            new ItemStack(
                Items.NETHERITE_LEGGINGS
            )
        );

        zombie.equipStack(

            EquipmentSlot.FEET,

            new ItemStack(
                Items.NETHERITE_BOOTS
            )
        );
    }

    private static void giveTotem(
        ZombieEntity zombie
    ) {

        zombie.equipStack(

            EquipmentSlot.OFFHAND,

            new ItemStack(
                Items.TOTEM_OF_UNDYING
            )
        );
    }

    private static void tick(
        MinecraftServer server
    ) {

        if (practiceZombie == null) {

            return;
        }

        if (practiceZombie.isRemoved()) {

            practiceZombie = null;

            return;
        }

        if (!practiceZombie.getEquippedStack(

            EquipmentSlot.OFFHAND

        ).isOf(Items.TOTEM_OF_UNDYING)) {

            giveTotem(practiceZombie);
        }

        if (practiceZombie.getEquippedStack(
                EquipmentSlot.HEAD
            ).isEmpty() ||

            practiceZombie.getEquippedStack(
                EquipmentSlot.CHEST
            ).isEmpty() ||

            practiceZombie.getEquippedStack(
                EquipmentSlot.LEGS
            ).isEmpty() ||

            practiceZombie.getEquippedStack(
                EquipmentSlot.FEET
            ).isEmpty()) {

            giveArmor(practiceZombie);
        }
    }

    private static void remove() {

        MinecraftClient mc =
            MinecraftClient.getInstance();

        MinecraftServer server = mc.getServer();

        if (server == null) {

            message("§cSingle-player only.");

            return;
        }

        server.execute(() -> {

            if (practiceZombie != null) {

                practiceZombie.discard();

                practiceZombie = null;

                message(

                    "§aPractice bot removed."
                );

            } else {

                message(

                    "§cNo practice bot found."
                );
            }
        });
    }

    private static void message(String text) {

        MinecraftClient mc =
            MinecraftClient.getInstance();

        mc.execute(() -> {

            if (mc.player != null) {

                mc.player.sendMessage(

                    Text.literal(

                        "§5[MACEPVP] §f" + text
                    ),

                    false
                );
            }
        });
    }
}
