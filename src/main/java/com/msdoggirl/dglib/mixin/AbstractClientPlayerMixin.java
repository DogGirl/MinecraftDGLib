package com.msdoggirl.dglib.mixin;

import com.msdoggirl.dglib.SkinSwapper;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void replaceSkinTexture(CallbackInfoReturnable<PlayerSkin> cir) {
        ResourceLocation texture = SkinSwapper.getSwappedSkinForPlayer((AbstractClientPlayer) (Object) this);
        if (texture != null) {
            PlayerSkin skin = cir.getReturnValue();
            cir.setReturnValue(new PlayerSkin(texture, skin.textureUrl(), skin.capeTexture(),
                    skin.elytraTexture(), skin.model(), skin.secure()));
        }
    }
}
