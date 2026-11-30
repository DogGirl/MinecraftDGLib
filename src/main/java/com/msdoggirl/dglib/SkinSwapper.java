package com.msdoggirl.dglib;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import com.msdoggirl.dglib.network.SkinAppearance;
import java.util.ArrayList;
import java.util.List;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@OnlyIn(Dist.CLIENT)
public class SkinSwapper {

    // Per-player data
    private static final Map<UUID, NativeImage> playerOriginalSkinImages = new HashMap<>();
    private static final Map<UUID, ResourceLocation> playerOriginalSkinLocations = new HashMap<>();
    private static final Map<UUID, ResourceLocation> playerSwappedSkinRLs = new HashMap<>();
    private static final Map<UUID, Map<String, String>> playerActiveLimbSwaps = new HashMap<>();
    private static final Map<UUID, Map<String, String>> playerActiveOverlays = new HashMap<>();
    private static final Map<UUID, Map<String, TintedOverlay>> playerActiveTintedOverlays = new HashMap<>();
    public static Map<UUID, String> playerFullSkinPaths = new HashMap<>();

    // Helper class for storing tinted overlay data
    public static class TintedOverlay {
        public String path;
        public int tintColor; // ARGB format

        public TintedOverlay(String path, int tintColor) {
            this.path = path;
            this.tintColor = tintColor;
        }
    }

    // ------------------ Mixin access ------------------

    public static boolean isSkinSwapped(UUID uuid) {
        return playerSwappedSkinRLs.containsKey(uuid);
    }

    public static ResourceLocation getSwappedSkinForPlayer(AbstractClientPlayer player) {
        UUID uuid = player.getUUID();
        return playerSwappedSkinRLs.get(uuid);
    }

    // ------------------ Internal ------------------

    public static void enableLimbSwap(UUID uuid, String limb, String path) {
        getActiveLimbSwaps(uuid).put(limb, path);
        regenerateSwappedSkin(uuid);
    }

    public static void disableLimbSwap(UUID uuid, String limb) {
        if (getActiveLimbSwaps(uuid).remove(limb) != null) regenerateSwappedSkin(uuid);
    }

    public static void enableLimbOverlay(UUID uuid, String limb, String path) {
        getActiveLimbOverlays(uuid).put(limb, path);
        regenerateSwappedSkin(uuid);
    }

    public static void disableLimbOverlay(UUID uuid, String limb) {
        if (getActiveLimbOverlays(uuid).remove(limb) != null) regenerateSwappedSkin(uuid);
    }

    public static void enableLimbTintedOverlay(UUID uuid, String limb, String path, int tintColor) {
        getActiveTintedOverlays(uuid).put(limb, new TintedOverlay(path, tintColor));
        regenerateSwappedSkin(uuid);
    }

    public static void disableLimbTintedOverlay(UUID uuid, String limb) {
        if (getActiveTintedOverlays(uuid).remove(limb) != null) regenerateSwappedSkin(uuid);
    }

    private static Map<String, String> getActiveLimbSwaps(UUID uuid) {
        return playerActiveLimbSwaps.computeIfAbsent(uuid, k -> new HashMap<>());
    }

    private static Map<String, String> getActiveLimbOverlays(UUID uuid) {
        return playerActiveOverlays.computeIfAbsent(uuid, k -> new HashMap<>());
    }

    private static Map<String, TintedOverlay> getActiveTintedOverlays(UUID uuid) {
        return playerActiveTintedOverlays.computeIfAbsent(uuid, k -> new HashMap<>());
    }

    public static void regenerateSwappedSkin(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getConnection() == null) return;
        if (mc.player.getUUID().equals(uuid)) publishPending = true;
        rebuildTexture(uuid);
    }

    private static void rebuildTexture(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        if (!playerFullSkinPaths.containsKey(uuid) && getActiveLimbSwaps(uuid).isEmpty()
                && getActiveLimbOverlays(uuid).isEmpty() && getActiveTintedOverlays(uuid).isEmpty()) {
            removeSwappedSkin(uuid);
            NativeImage cached = playerOriginalSkinImages.remove(uuid);
            if (cached != null) cached.close();
            playerOriginalSkinLocations.remove(uuid);
            return;
        }
        AbstractClientPlayer player = (AbstractClientPlayer) mc.level.getPlayerByUUID(uuid);
        if (player == null) return;

        PlayerInfo info = mc.getConnection().getPlayerInfo(uuid);
        if (info == null) return;

        ResourceLocation originalLocation = info.getSkin().texture();
        NativeImage originalImage = playerOriginalSkinImages.get(uuid);

        if (originalImage == null || !originalLocation.equals(playerOriginalSkinLocations.get(uuid))) {
            NativeImage updated = backupOriginalSkin(originalLocation);
            if (updated == null) {
                removeSwappedSkin(uuid);
                playerOriginalSkinLocations.put(uuid, null);
                return;
            }
            if (originalImage != null) originalImage.close();
            originalImage = updated;
            playerOriginalSkinImages.put(uuid, originalImage);
            playerOriginalSkinLocations.put(uuid, originalLocation);
        }
        NativeImage modified = new NativeImage(originalImage.format(), originalImage.getWidth(), originalImage.getHeight(), false);
        copyFullImage(originalImage, modified);

        // Apply full skin if set
        String fullPath = playerFullSkinPaths.get(uuid);
        if (fullPath != null) {
            NativeImage fullSrc = loadAltImage(fullPath);
            if (fullSrc != null) {
                applyLimbPixels(fullSrc, modified, "full");
                fullSrc.close();
            }
        }

        // Apply limb swaps
        Map<String, String> limbs = getActiveLimbSwaps(uuid);
        for (Map.Entry<String, String> entry : limbs.entrySet()) {
            NativeImage limbSrc = loadAltImage(entry.getValue());
            if (limbSrc != null) {
                applyLimbPixels(limbSrc, modified, entry.getKey());
                limbSrc.close();
            }
        }

        // Apply overlays
        Map<String, String> overlays = getActiveLimbOverlays(uuid);
        for (Map.Entry<String, String> entry : overlays.entrySet()) {
            NativeImage overlaySrc = loadAltImage(entry.getValue());
            if (overlaySrc != null) {
                applyLimbOverlay(overlaySrc, modified, entry.getKey());
                overlaySrc.close();
            }
        }

        // Apply tinted overlays
        Map<String, TintedOverlay> tintedOverlays = getActiveTintedOverlays(uuid);
        for (Map.Entry<String, TintedOverlay> entry : tintedOverlays.entrySet()) {
            NativeImage overlaySrc = loadAltImage(entry.getValue().path);
            if (overlaySrc != null) {
                applyLimbTintedOverlay(overlaySrc, modified, entry.getKey(), entry.getValue().tintColor);
                overlaySrc.close();
            }
        }

        // Register or update dynamic texture
        DynamicTexture texture = new DynamicTexture(modified);
        ResourceLocation newRL = mc.getTextureManager().register("dglib_swapped_" + uuid.toString().replace("-", ""), texture);
        ResourceLocation oldRL = playerSwappedSkinRLs.put(uuid, newRL);
        if (oldRL != null && !oldRL.equals(newRL)) {
            mc.getTextureManager().release(oldRL);
        }
    }

    private static void removeSwappedSkin(UUID uuid) {
        ResourceLocation rl = playerSwappedSkinRLs.remove(uuid);
        if (rl != null) {
            Minecraft.getInstance().getTextureManager().release(rl);
        }
    }

    private static SkinAppearance lastPublished;
    private static boolean publishPending;
    private static final Map<UUID, SkinAppearance> incoming = new HashMap<>();

    private static SkinAppearance snapshot(UUID id) {
        List<SkinAppearance.Layer> layers = new ArrayList<>();
        String full = playerFullSkinPaths.get(id);
        if (full != null) layers.add(new SkinAppearance.Layer(SkinAppearance.Kind.REPLACE, "full", full, -1));
        getActiveLimbSwaps(id).forEach((part, path) ->
                layers.add(new SkinAppearance.Layer(SkinAppearance.Kind.REPLACE, part, path, -1)));
        getActiveLimbOverlays(id).forEach((part, path) ->
                layers.add(new SkinAppearance.Layer(SkinAppearance.Kind.OVERLAY, part, path, -1)));
        getActiveTintedOverlays(id).forEach((part, overlay) ->
                layers.add(new SkinAppearance.Layer(SkinAppearance.Kind.TINT, part, overlay.path, overlay.tintColor)));
        return new SkinAppearance(id, layers);
    }

    public static void receive(SkinAppearance appearance) {
        incoming.put(appearance.player(), appearance);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getConnection() == null) return;
        if (publishPending) {
            SkinAppearance state = snapshot(mc.player.getUUID());
            if (!state.equals(lastPublished)) state.publish();
            lastPublished = state;
            publishPending = false;
        }
        var pending = incoming.values().iterator();
        while (pending.hasNext()) {
            SkinAppearance state = pending.next();
            UUID id = state.player();
            if (!state.layers().isEmpty() && (mc.level.getPlayerByUUID(id) == null || mc.getConnection().getPlayerInfo(id) == null)) continue;
            pending.remove();

            playerFullSkinPaths.remove(id);
            playerActiveLimbSwaps.remove(id);
            playerActiveOverlays.remove(id);
            playerActiveTintedOverlays.remove(id);
            for (SkinAppearance.Layer layer : state.layers()) {
                switch (layer.kind()) {
                    case REPLACE -> {
                        if (layer.part().equals("full")) playerFullSkinPaths.put(id, layer.path());
                        else getActiveLimbSwaps(id).put(layer.part(), layer.path());
                    }
                    case OVERLAY -> getActiveLimbOverlays(id).put(layer.part(), layer.path());
                    case TINT -> getActiveTintedOverlays(id).put(layer.part(), new TintedOverlay(layer.path(), layer.tint()));
                }
            }
            rebuildTexture(id);
            if (id.equals(mc.player.getUUID())) lastPublished = snapshot(id);
        }
        // Vanilla can finish loading an account skin after the first composite was made.
        for (UUID id : new ArrayList<>(playerOriginalSkinLocations.keySet())) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(id);
            if (info != null && !info.getSkin().texture().equals(playerOriginalSkinLocations.get(id))) rebuildTexture(id);
        }
    }

    private static NativeImage backupOriginalSkin(ResourceLocation location) {
        // Read the texture selected by vanilla, including its legacy skin conversion.
        var manager = Minecraft.getInstance().getTextureManager();
        var texture = manager.getTexture(location);
        if (texture == net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getTexture()) return null;
        int previous = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
        try {
            texture.bind();
            int width = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_WIDTH);
            int height = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_HEIGHT);
            if (width != 64 || height != 64) return null;
            NativeImage image = new NativeImage(width, height, false);
            image.downloadTexture(0, false);
            return image;
        } finally {
            com.mojang.blaze3d.platform.GlStateManager._bindTexture(previous);
        }
    }

    private static boolean isValidSkin(NativeImage img) {
        return img.getWidth() == 64 && (img.getHeight() == 32 || img.getHeight() == 64);
    }

    private static NativeImage loadAltImage(String path) {
        if (path == null) return null;
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath("dglib", path);
        Minecraft mc = Minecraft.getInstance();
        try {
            var resource = mc.getResourceManager().getResource(rl);
            if (resource.isPresent()) {
                try (InputStream stream = resource.get().open()) {
                    NativeImage img = NativeImage.read(stream);
                    if (isValidSkin(img)) {
                        return img;
                    }
                    img.close();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    // Pixel manipulation methods (unchanged)

    private static void applyLimbPixels(NativeImage src, NativeImage dst, String limb) {
        switch (limb.toLowerCase()) {
            case "left_arm":
                copyRect(src, dst, 32, 48, 32, 48, 16, 16);
                copyRect(src, dst, 48, 48, 48, 48, 16, 16);
                break;
            case "right_arm":
                copyRect(src, dst, 40, 16, 40, 16, 16, 16);
                copyRect(src, dst, 40, 32, 40, 32, 16, 16);
                break;
            case "left_leg":
                copyRect(src, dst, 16, 48, 16, 48, 16, 16);
                copyRect(src, dst, 0, 48, 0, 48, 16, 16);
                break;
            case "right_leg":
                copyRect(src, dst, 0, 16, 0, 16, 16, 16);
                copyRect(src, dst, 0, 32, 0, 32, 16, 16);
                break;
            case "head":
                copyRect(src, dst, 0, 0, 0, 0, 64, 16);
                copyRect(src, dst, 32, 0, 32, 0, 32, 16);
                break;
            case "body":
                copyRect(src, dst, 16, 16, 16, 16, 24, 16);
                copyRect(src, dst, 16, 32, 16, 32, 24, 16);
                break;
            case "full":
                copyFullImage(src, dst);
                break;
        }
    }

    private static void applyLimbOverlay(NativeImage src, NativeImage dst, String limb) {
        applyLimbTintedOverlay(src, dst, limb, 0xFFFFFFFF);
    }

    private static void applyLimbTintedOverlay(NativeImage src, NativeImage dst, String limb, int tintColor) {
        switch (limb.toLowerCase(java.util.Locale.ROOT)) {
            case "head" -> overlayLayers(src, dst, 0, 0, 32, 0, 32, tintColor);
            case "body" -> overlayLayers(src, dst, 16, 16, 16, 32, 24, tintColor);
            case "right_arm" -> overlayLayers(src, dst, 40, 16, 40, 32, 16, tintColor);
            case "left_arm" -> overlayLayers(src, dst, 32, 48, 48, 48, 16, tintColor);
            case "right_leg" -> overlayLayers(src, dst, 0, 16, 0, 32, 16, tintColor);
            case "left_leg" -> overlayLayers(src, dst, 16, 48, 0, 48, 16, tintColor);
            case "full" -> {
                for (String part : FULL_OVERLAY_PARTS) {
                    applyLimbTintedOverlay(src, dst, part, tintColor);
                }
            }
        }
    }

    private static final String[] FULL_OVERLAY_PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    private static void overlayLayers(NativeImage src, NativeImage dst, int baseX, int baseY,
                                      int outerX, int outerY, int width, int tintColor) {
        for (int y = 0; y < 16 && baseY + y < dst.getHeight(); y++) {
            for (int x = 0; x < width; x++) {
                int base = baseY + y < src.getHeight() ? src.getPixelRGBA(baseX + x, baseY + y) : 0;
                boolean paintsBase = (base >>> 24) != 0;
                if (paintsBase) {
                    int background = dst.getPixelRGBA(baseX + x, baseY + y);
                    dst.setPixelRGBA(baseX + x, baseY + y, blendOverlay(tint(base, tintColor), background));
                }

                if (outerY + y >= dst.getHeight()) continue;
                int outer = outerY + y < src.getHeight() ? src.getPixelRGBA(outerX + x, outerY + y) : 0;
                if (paintsBase) {
                    // The overlay owns both layers here, including an empty or translucent outer pixel.
                    dst.setPixelRGBA(outerX + x, outerY + y, (outer >>> 24) == 0 ? 0 : tint(outer, tintColor));
                } else if ((outer >>> 24) != 0) {
                    int background = dst.getPixelRGBA(outerX + x, outerY + y);
                    dst.setPixelRGBA(outerX + x, outerY + y, blendOverlay(tint(outer, tintColor), background));
                }
            }
        }
    }

    private static int tint(int pixel, int color) {
        int high = ((pixel >>> 16) & 255) * ((color >>> 16) & 255) / 255;
        int mid = ((pixel >>> 8) & 255) * ((color >>> 8) & 255) / 255;
        int low = (pixel & 255) * (color & 255) / 255;
        return (pixel & 0xFF000000) | (high << 16) | (mid << 8) | low;
    }

    private static int blendOverlay(int pixel, int background) {
        int alpha = pixel >>> 24;
        if (alpha == 255) return pixel;
        float weight = alpha / 255f;
        int high = (int) (((pixel >>> 16) & 255) * weight + ((background >>> 16) & 255) * (1 - weight));
        int mid = (int) (((pixel >>> 8) & 255) * weight + ((background >>> 8) & 255) * (1 - weight));
        int low = (int) ((pixel & 255) * weight + (background & 255) * (1 - weight));
        return (alpha << 24) | (high << 16) | (mid << 8) | low;
    }

    private static void copyRect(NativeImage src, NativeImage dst, int sx, int sy, int dx, int dy, int w, int h) {
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                dst.setPixelRGBA(dx + x, dy + y, src.getPixelRGBA(sx + x, sy + y));
            }
        }
    }

    private static void copyFullImage(NativeImage src, NativeImage dst) {
        copyRect(src, dst, 0, 0, 0, 0, src.getWidth(), src.getHeight());
    }

    public static void cleanup() {
        for (UUID uuid : new HashMap<>(playerOriginalSkinImages).keySet()) {
            NativeImage img = playerOriginalSkinImages.remove(uuid);
            if (img != null) img.close();
            removeSwappedSkin(uuid);
        }
        incoming.clear();
        publishPending = false;
        lastPublished = null;
        playerOriginalSkinLocations.clear();
        playerActiveLimbSwaps.clear();
        playerFullSkinPaths.clear();
        playerActiveOverlays.clear();
        playerActiveTintedOverlays.clear();
    }
}