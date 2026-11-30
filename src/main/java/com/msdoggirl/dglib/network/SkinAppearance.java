package com.msdoggirl.dglib.network;

import com.msdoggirl.dglib.SkinSwapper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.msdoggirl.dglib.capability.CapabilityHandler;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

import java.util.UUID;


public record SkinAppearance(UUID player, List<Layer> layers) implements CustomPacketPayload {
    public enum Kind implements StringRepresentable {
        REPLACE, OVERLAY, TINT;

        public String getSerializedName() {
            return name();
        }
    }
    public record Layer(Kind kind, String part, String path, int tint) {
        public static final Codec<Layer> SAVE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
                StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(Layer::kind),
                Codec.STRING.fieldOf("part").forGetter(Layer::part),
                Codec.STRING.fieldOf("path").forGetter(Layer::path),
                Codec.INT.fieldOf("tint").forGetter(Layer::tint)
        ).apply(instance, Layer::new));
    }
    private static final List<String> PARTS = List.of("head", "body", "left_arm", "right_arm", "left_leg", "right_leg", "full");


    public static final Type<SkinAppearance> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("dglib", "appearance"));
    public static final StreamCodec<FriendlyByteBuf, SkinAppearance> CODEC = StreamCodec.ofMember(SkinAppearance::write, SkinAppearance::read);
    public Type<SkinAppearance> type() { return TYPE; }

    public SkinAppearance {
        layers = List.copyOf(layers);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(player);
        buf.writeVarInt(layers.size());
        for (Layer layer : layers) {
            buf.writeEnum(layer.kind());
            buf.writeUtf(layer.part(), 16);
            buf.writeUtf(layer.path(), 256);
            buf.writeInt(layer.tint());
        }
    }

    public static SkinAppearance read(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        int count = buf.readVarInt();
        if (count < 0 || count > 21) throw new IllegalArgumentException("Invalid skin layer count");
        List<Layer> layers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Layer layer = new Layer(buf.readEnum(Kind.class), buf.readUtf(16), buf.readUtf(256), buf.readInt());
            if (!PARTS.contains(layer.part()) || !layer.path().matches("[a-z0-9_./-]+\\.png") || layer.path().contains(".."))
                throw new IllegalArgumentException("Invalid skin layer");
            layers.add(layer);
        }
        return new SkinAppearance(id, layers);
    }

    public static void track(ServerPlayer viewer, ServerPlayer target) {
        SkinAppearance state = new SkinAppearance(target.getUUID(), target.getData(CapabilityHandler.SKIN_LAYERS));
        PacketDistributor.sendToPlayer(viewer, state);
    }

    private void accept(ServerPlayer sender) {
        if (!sender.getUUID().equals(player)) return;
        if (layers.isEmpty()) sender.removeData(CapabilityHandler.SKIN_LAYERS);
        else sender.setData(CapabilityHandler.SKIN_LAYERS, layers);
        PacketDistributor.sendToPlayersTrackingEntity(sender, this);
    }

    public void publish() {
        PacketDistributor.sendToServer(this);
    }

    public static void handle(SkinAppearance state, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer sender) state.accept(sender);
        else SkinSwapper.receive(state);
    }
}
