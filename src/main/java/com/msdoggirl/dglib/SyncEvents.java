package com.msdoggirl.dglib;

import com.msdoggirl.dglib.capability.CapabilityHandler;
import com.msdoggirl.dglib.network.GlowSyncPacket;
import com.msdoggirl.dglib.network.SkinAppearance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

@EventBusSubscriber(modid = DGLib.MODID)
public class SyncEvents {
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer tracker && event.getTarget() instanceof ServerPlayer target) {

            sync(tracker, target);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, player);
    }

    private static void sync(ServerPlayer recipient, ServerPlayer target) {
        SkinAppearance.track(recipient, target);
        var data = target.getData(CapabilityHandler.GLOW_DATA);
        UUID uuid = target.getUUID();
        send(recipient, uuid, "head", data.isHeadGlowing(), data.getHeadColor(), data.getHeadMask());
        send(recipient, uuid, "body", data.isBodyGlowing(), data.getBodyColor(), data.getBodyMask());
        send(recipient, uuid, "right_arm", data.isRightArmGlowing(), data.getRightArmColor(), data.getRightArmMask());
        send(recipient, uuid, "left_arm", data.isLeftArmGlowing(), data.getLeftArmColor(), data.getLeftArmMask());
        send(recipient, uuid, "right_leg", data.isRightLegGlowing(), data.getRightLegColor(), data.getRightLegMask());
        send(recipient, uuid, "left_leg", data.isLeftLegGlowing(), data.getLeftLegColor(), data.getLeftLegMask());
    }

    private static void send(ServerPlayer recipient, UUID uuid, String limb, boolean enabled, int color, ResourceLocation mask) {
        PacketDistributor.sendToPlayer(recipient, new GlowSyncPacket(uuid, limb, color, enabled && mask != null,
                mask == null ? ResourceLocation.withDefaultNamespace("empty") : mask));
    }
}
