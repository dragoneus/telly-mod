package com.dragoneus.tellymod;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

@Mod(modid = TellyMod.MODID, name = TellyMod.NAME, version = TellyMod.VERSION,
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class TellyMod {

    public static final String MODID = "tellymod";
    public static final String NAME = "Telly Mod by DragonEus";
    public static final String VERSION = "1.0.2";
    public static final Logger LOGGER = LogManager.getLogger("TellyMod");

    public static TellyConfig config;
    public static KeyBinding activateKey;
    public static KeyBinding settingsKey;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new TellyConfig(event.getSuggestedConfigurationFile());
        config.load();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        activateKey = new KeyBinding("Toggle Auto Telly", Keyboard.KEY_V, NAME);
        settingsKey = new KeyBinding("Open Telly Settings", Keyboard.KEY_RSHIFT, NAME);
        ClientRegistry.registerKeyBinding(activateKey);
        ClientRegistry.registerKeyBinding(settingsKey);

        MinecraftForge.EVENT_BUS.register(new TellyController());
        LOGGER.info("Telly Mod by DragonEus " + VERSION + " initialised (keys registered, events registered)");
    }
}
