package com.msdoggirl.dglib.network;

import com.msdoggirl.dglib.DGLib;
import com.msdoggirl.dglib.capability.CapabilityHandler;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Locale;
import java.util.UUID;

public record GlowChangePacket(UUID playerUUID, String limb, int colorARGB, boolean enabled,
        ResourceLocation mask) implements CustomPacketPayload {
    public static final Type<GlowChangePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(DGLib.MODID, "glow_change"));
    public static final StreamCodec<FriendlyByteBuf, GlowChangePacket> CODEC = StreamCodec.ofMember(GlowChangePacket::write, GlowChangePacket::read);

    @Override
    public Type<GlowChangePacket> type() { return TYPE; }

    private void write(FriendlyByteBuf buf) {
        buf.writeUUID(playerUUID);
        buf.writeUtf(limb);
        buf.writeInt(colorARGB);
        buf.writeBoolean(enabled);
        buf.writeResourceLocation(mask);
    }

    private static GlowChangePacket read(FriendlyByteBuf buf) {
        return new GlowChangePacket(buf.readUUID(), buf.readUtf(), buf.readInt(), buf.readBoolean(), buf.readResourceLocation());
    }

    public static void handle(GlowChangePacket msg, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer sender) || !sender.getUUID().equals(msg.playerUUID)) return;
        var data = sender.getData(CapabilityHandler.GLOW_DATA);
        switch (msg.limb.toLowerCase(Locale.ROOT)) {
            case "head" -> {
                data.setHeadGlowing(msg.enabled);
                data.setHeadColor(msg.colorARGB);
                data.setHeadMask(msg.mask);
            }
            case "body" -> {
                data.setBodyGlowing(msg.enabled);
                data.setBodyColor(msg.colorARGB);
                data.setBodyMask(msg.mask);
            }
            case "right_arm" -> {
                data.setRightArmGlowing(msg.enabled);
                data.setRightArmColor(msg.colorARGB);
                data.setRightArmMask(msg.mask);
            }
            case "left_arm" -> {
                data.setLeftArmGlowing(msg.enabled);
                data.setLeftArmColor(msg.colorARGB);
                data.setLeftArmMask(msg.mask);
            }
            case "right_leg" -> {
                data.setRightLegGlowing(msg.enabled);
                data.setRightLegColor(msg.colorARGB);
                data.setRightLegMask(msg.mask);
            }
            case "left_leg" -> {
                data.setLeftLegGlowing(msg.enabled);
                data.setLeftLegColor(msg.colorARGB);
                data.setLeftLegMask(msg.mask);
            }
            default -> { return; }
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sender,
                new GlowSyncPacket(msg.playerUUID, msg.limb, msg.colorARGB, msg.enabled, msg.mask));
    }
}
