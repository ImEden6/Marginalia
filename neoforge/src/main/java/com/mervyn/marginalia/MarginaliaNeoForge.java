package com.mervyn.marginalia;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(Constants.MOD_ID)
public class MarginaliaNeoForge {

    public MarginaliaNeoForge(IEventBus eventBus) {
        Marginalia.init();
    }
}
