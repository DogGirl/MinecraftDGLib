package com.msdoggirl.dglib.network;

import com.msdoggirl.dglib.SkinSwapper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.msdoggirl.dglib.capability.SkinData;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import com.msdoggirl.dglib.DGLib;
import java.util.function.Supplier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record SkinAppearance(UUID player, List<Layer> layers) {
    public enum Kind { REPLACE, OVERLAY, TINT }
    public record Layer(Kind kind, String part, String path, int tint) {
        public boolean isValid() {
            return PARTS.contains(part) && path.length() <= 256
                    && path.matches("[a-z0-9_./-]+\\.png") && !path.contains("..");
        }
    }
    private static final List<String> PARTS = List.of("head", "body", "left_arm", "right_arm", "left_leg", "right_leg", "full");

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
            if (!layer.isValid())
                throw new IllegalArgumentException("Invalid skin layer");
            layers.add(layer);
        }
        return new SkinAppearance(id, layers);
    }

    public static void track(ServerPlayer viewer, ServerPlayer target) {
        target.getCapability(SkinData.CAPABILITY).ifPresent(data ->
                DGLib.NETWORK.send(PacketDistributor.PLAYER.with(() -> viewer),
                        new SkinAppearance(target.getUUID(), data.layers())));
    }

    private void accept(ServerPlayer sender) {
        if (!sender.getUUID().equals(player)) return;
        sender.getCapability(SkinData.CAPABILITY).ifPresent(data -> data.setLayers(layers));
        DGLib.NETWORK.send(PacketDistributor.TRACKING_ENTITY.with(() -> sender), this);
    }

    public void publish() {
        DGLib.NETWORK.sendToServer(this);
    }

    public static void handle(SkinAppearance state, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        if (context.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
            ServerPlayer sender = context.getSender();
            if (sender != null) context.enqueueWork(() -> state.accept(sender));
        } else if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
            context.enqueueWork(() -> SkinSwapper.receive(state));
        }
        context.setPacketHandled(true);
    }
}
