package com.erikedits.sleepculprits.neoforge;

import com.erikedits.sleepculprits.SleepCulprits;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** NeoForge entry point. All the work is done by the mixins in the shared code. */
@Mod(value = SleepCulprits.MOD_ID, dist = Dist.CLIENT)
public final class SleepCulpritsNeoForge {
    public SleepCulpritsNeoForge() {
    }
}
