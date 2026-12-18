package com.daqem.arc.test.forge;

import com.daqem.arc.test.TestMod;
import net.minecraftforge.fml.common.Mod;

@Mod(TestMod.MOD_ID)
public class TestModForge {
    public TestModForge() {
        TestMod.init();
    }
}
