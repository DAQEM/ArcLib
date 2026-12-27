package com.daqem.arc.fabric;

import com.daqem.arc.Arc;
import net.fabricmc.api.ModInitializer;

public class ArcFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        Arc.init();
    }
}
