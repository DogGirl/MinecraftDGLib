package com.msdoggirl.dglib;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = DGLib.MODID, value = Dist.CLIENT)
public class ClientSkinEvents {
    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        SkinSwapper.tick();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        SkinSwapper.cleanup();
    }
}
