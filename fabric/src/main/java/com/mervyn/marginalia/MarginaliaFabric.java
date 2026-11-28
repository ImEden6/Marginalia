package com.mervyn.marginalia;

import net.fabricmc.api.ModInitializer;

public class MarginaliaFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        Marginalia.init();
    }
}
