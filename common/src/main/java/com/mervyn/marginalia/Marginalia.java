package com.mervyn.marginalia;

import com.mervyn.marginalia.item.ModItems;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.team.ServerConfig;
import com.mervyn.marginalia.team.Teams;

public class Marginalia {

    public static void init() {
        Constants.LOG.info("Initializing {} on {}", Constants.MOD_NAME, Services.PLATFORM.getPlatformName());
        ModItems.init();
        ServerConfig.load();
        Teams.find();
    }
}
