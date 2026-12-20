package com.dragoneus.tellymod;

import java.io.File;
import net.minecraftforge.common.config.Configuration;

public class TellyConfig {

    private static final String CAT = "general";

    private final Configuration cfg;

    public boolean enabled = true;
    public int triggerDistance = 4;
    public boolean restoreCamera = true;
    public float rotationSpeed = 180.0F;
    public int placeDelay = 2;
    public boolean stopOnFall = true;

    public TellyConfig(File file) {
        this.cfg = new Configuration(file);
    }

    public void load() {
        try {
            cfg.load();
            enabled = cfg.getBoolean("enabled", CAT, true, "Master switch for Auto Telly");
            triggerDistance = cfg.getInt("triggerDistance", CAT, 4, 0, 32,
                    "Blocks to travel after activation before Telly starts (0 = start immediately)");
            restoreCamera = cfg.getBoolean("restoreCamera", CAT, true,
                    "Instantly restore original yaw/pitch when Auto Telly stops");
            rotationSpeed = cfg.getFloat("rotationSpeed", CAT, 180.0F, 5.0F, 180.0F,
                    "Max camera rotation per tick in degrees (180 = instant)");
            placeDelay = cfg.getInt("placeDelay", CAT, 2, 1, 4,
                    "Air ticks to wait after jumping before aiming at the next block");
            stopOnFall = cfg.getBoolean("stopOnFall", CAT, true,
                    "Stop Auto Telly when falling (so you can use water/blocks to save yourself)");
        } catch (Exception ex) {
            TellyMod.LOGGER.error("Failed to load config, using defaults", ex);
        } finally {
            if (cfg.hasChanged()) {
                cfg.save();
            }
        }
    }

    public void save() {
        try {
            cfg.get(CAT, "enabled", true).set(enabled);
            cfg.get(CAT, "triggerDistance", 4).set(triggerDistance);
            cfg.get(CAT, "restoreCamera", true).set(restoreCamera);
            cfg.get(CAT, "rotationSpeed", 180.0D).set((double) rotationSpeed);
            cfg.get(CAT, "placeDelay", 2).set(placeDelay);
            cfg.get(CAT, "stopOnFall", true).set(stopOnFall);
            cfg.save();
        } catch (Exception ex) {
            TellyMod.LOGGER.error("Failed to save config", ex);
        }
    }
}
