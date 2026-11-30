package com.msdoggirl.dglib;

import com.msdoggirl.dglib.capability.CapabilityHandler;
import com.msdoggirl.dglib.network.GlowChangePacket;
import com.msdoggirl.dglib.network.GlowSyncPacket;
import com.msdoggirl.dglib.network.SkinAppearance;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(DGLib.MODID)
public class DGLib {
    public static final String MODID = "dglib";

    public DGLib(IEventBus bus) {
        CapabilityHandler.ATTACHMENTS.register(bus);
        bus.addListener(DGLib::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playBidirectional(SkinAppearance.TYPE, SkinAppearance.CODEC, SkinAppearance::handle);
        registrar.playToServer(GlowChangePacket.TYPE, GlowChangePacket.CODEC, GlowChangePacket::handle);
        registrar.playToClient(GlowSyncPacket.TYPE, GlowSyncPacket.CODEC, GlowSyncPacket::handle);
    }
}
