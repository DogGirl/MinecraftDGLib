package com.msdoggirl.dglib.network;

import com.msdoggirl.dglib.DGLib;
import com.msdoggirl.dglib.api.ColoredSkinGlowLayerAPI;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Locale;
import java.util.UUID;

public record GlowSyncPacket(UUID playerUUID, String limb, int colorARGB, boolean enabled,
        ResourceLocation mask) implements CustomPacketPayload {
    public static final Type<GlowSyncPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(DGLib.MODID, "glow_sync"));
    public static final StreamCodec<FriendlyByteBuf, GlowSyncPacket> CODEC = StreamCodec.ofMember(GlowSyncPacket::write, GlowSyncPacket::read);

    @Override
    public Type<GlowSyncPacket> type() { return TYPE; }

    private void write(FriendlyByteBuf buf) {
        buf.writeUUID(playerUUID);
        buf.writeUtf(limb);
        buf.writeInt(colorARGB);
        buf.writeBoolean(enabled);
        buf.writeResourceLocation(mask);
    }

    private static GlowSyncPacket read(FriendlyByteBuf buf) {
        return new GlowSyncPacket(buf.readUUID(), buf.readUtf(), buf.readInt(), buf.readBoolean(), buf.readResourceLocation());
    }

    public static void handle(GlowSyncPacket msg, IPayloadContext context) {
        switch (msg.limb.toLowerCase(Locale.ROOT)) {
            case "head" -> ColoredSkinGlowLayerAPI.setHeadGlowColored(msg.playerUUID, msg.mask, msg.colorARGB, msg.enabled);
            case "body" -> ColoredSkinGlowLayerAPI.setBodyGlowColored(msg.playerUUID, msg.mask, msg.colorARGB, msg.enabled);
            case "right_arm" -> ColoredSkinGlowLayerAPI.setRightArmGlowColored(msg.playerUUID, msg.mask, msg.colorARGB, msg.enabled);
            case "left_arm" -> ColoredSkinGlowLayerAPI.setLeftArmGlowColored(msg.playerUUID, msg.mask, msg.colorARGB, msg.enabled);
            case "right_leg" -> ColoredSkinGlowLayerAPI.setRightLegGlowColored(msg.playerUUID, msg.mask, msg.colorARGB, msg.enabled);
            case "left_leg" -> ColoredSkinGlowLayerAPI.setLeftLegGlowColored(msg.playerUUID, msg.mask, msg.colorARGB, msg.enabled);
        }
    }
}
