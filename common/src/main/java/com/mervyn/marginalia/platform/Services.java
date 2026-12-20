package com.mervyn.marginalia.platform;

import com.mervyn.marginalia.platform.services.INetworkHelper;
import com.mervyn.marginalia.platform.services.IPlatformHelper;
import com.mervyn.marginalia.platform.services.IRegistryHelper;
import com.mervyn.marginalia.platform.services.ITransferHelper;

import java.util.ServiceLoader;

public class Services {

    public static final IPlatformHelper PLATFORM = load(IPlatformHelper.class);
    public static final IRegistryHelper REGISTRY = load(IRegistryHelper.class);
    public static final INetworkHelper NETWORK = load(INetworkHelper.class);
    public static final ITransferHelper TRANSFER = load(ITransferHelper.class);

    public static <T> T load(Class<T> clazz) {
        return ServiceLoader.load(clazz, Services.class.getClassLoader())
                .findFirst()
                .orElseThrow(() -> new NullPointerException("Failed to load service for " + clazz.getName()));
    }
}
