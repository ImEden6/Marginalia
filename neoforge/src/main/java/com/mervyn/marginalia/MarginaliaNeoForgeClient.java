package com.mervyn.marginalia;

import com.mervyn.marginalia.client.ClientConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class MarginaliaNeoForgeClient {

    public MarginaliaNeoForgeClient() {
        ClientConfig.load();
    }
}
