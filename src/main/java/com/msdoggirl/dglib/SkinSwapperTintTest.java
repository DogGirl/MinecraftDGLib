package com.msdoggirl.dglib;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.msdoggirl.dglib.gui.ColorPickerScreen;
import com.msdoggirl.dglib.network.GlowChangePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

@EventBusSubscriber(modid = DGLib.MODID, value = Dist.CLIENT)
public class SkinSwapperTintTest {
    private static final String SKIN = "textures/skins/test_skin.png";
    private static final ResourceLocation MASK =
            ResourceLocation.fromNamespaceAndPath(DGLib.MODID, "textures/skins/cyber_glow.png");

    private static final List<String> PARTS = List.of("head", "body", "left_arm", "right_arm", "left_leg", "right_leg");

    private enum Effect {
        REPLACE, OVERLAY, TINT, GLOW
    }

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        var root = Commands.literal("dglibtest").executes(context -> {
            Minecraft.getInstance().tell(SkinSwapperTintTest::openDemo);
            return 1;
        });

        var clear = Commands.literal("clear").executes(context -> clearParts(PARTS));
        for (String part : PARTS) {
            clear.then(Commands.literal(part).executes(context -> clearParts(List.of(part))));
        }
        root.then(clear);

        for (Effect effect : Effect.values()) {
            var branch = Commands.literal(effect.name().toLowerCase(java.util.Locale.ROOT));
            for (String part : PARTS) {
                branch.then(target(part, List.of(part), effect));
            }
            branch.then(target("all", PARTS, effect));
            root.then(branch);
        }
        event.getDispatcher().register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> target(String label, List<String> parts, Effect effect) {
        return Commands.literal(label)
                .executes(context -> runEffect(label, parts, effect, true))
                .then(Commands.literal("off").executes(context -> runEffect(label, parts, effect, false)));
    }

    private static int runEffect(String label, List<String> parts, Effect effect, boolean enabled) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        UUID id = mc.player.getUUID();
        if (enabled && (effect == Effect.TINT || effect == Effect.GLOW)) {
            String title = label.replace('_', ' ') + " " + effect.name().toLowerCase(java.util.Locale.ROOT);
            mc.tell(() -> ColorPickerScreen.openWithPlayerPreview(Component.literal(title), List.of(
                    new ColorPickerScreen.ColorTab(Component.literal(title), effect == Effect.GLOW ? 0xFF44FFFF : 0xFFFF5544,
                            color -> parts.forEach(part -> apply(id, part, effect, true, color))))));
        } else {
            parts.forEach(part -> apply(id, part, effect, enabled, 0xFFFFFFFF));
        }
        return 1;
    }

    private static void apply(UUID id, String part, Effect effect, boolean enabled, int color) {
        switch (effect) {
            case REPLACE -> {
                if (enabled) SkinSwapper.enableLimbSwap(id, part, SKIN);
                else SkinSwapper.disableLimbSwap(id, part);
            }
            case OVERLAY -> {
                if (enabled) SkinSwapper.enableLimbOverlay(id, part, SKIN);
                else SkinSwapper.disableLimbOverlay(id, part);
            }
            case TINT -> {
                if (enabled) SkinSwapper.enableLimbTintedOverlay(id, part, SKIN, color);
                else SkinSwapper.disableLimbTintedOverlay(id, part);
            }
            case GLOW -> PacketDistributor.sendToServer(new GlowChangePacket(id, part, color, enabled, MASK));
        }
    }

    private static int clearParts(List<String> parts) {
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        for (String part : parts) {
            for (Effect effect : Effect.values()) apply(player.getUUID(), part, effect, false, 0);
        }
        player.displayClientMessage(Component.literal("Cleared skin and glow effects for " +
                (parts.size() == 1 ? parts.get(0).replace('_', ' ') : "all body parts") + "."), false);
        return 1;
    }

    private static void openDemo() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        UUID id = player.getUUID();
        player.displayClientMessage(Component.literal("Try /dglibtest replace, overlay, tint, or glow. Press Tab to choose a body part."), false);
        ColorPickerScreen.openWithPlayerPreview(Component.literal("DGLib skin and glow test"), List.of(
                new ColorPickerScreen.ColorTab(Component.literal("Left arm tint"), 0xFFFF5544,
                        color -> apply(id, "left_arm", Effect.TINT, true, color)),
                new ColorPickerScreen.ColorTab(Component.literal("Right arm glow"), 0xFF44FFFF,
                        color -> apply(id, "right_arm", Effect.GLOW, true, color))));
    }
}
