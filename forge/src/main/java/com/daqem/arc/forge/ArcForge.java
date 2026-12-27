package com.daqem.arc.forge;

import com.daqem.arc.Arc;
import net.minecraftforge.fml.common.Mod;

@Mod(Arc.MOD_ID)
public class ArcForge {

    public ArcForge() {
        Arc.init();
    }
}
