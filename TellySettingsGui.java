package com.dragoneus.tellymod;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;

public class TellySettingsGui extends GuiScreen {

    private static final int ID_ENABLED = 1;
    private static final int ID_KEY = 2;
    private static final int ID_RESTORE = 3;
    private static final int ID_FALL = 4;
    private static final int ID_DIST_MINUS = 10;
    private static final int ID_DIST_VALUE = 11;
    private static final int ID_DIST_PLUS = 12;
    private static final int ID_SPEED_MINUS = 20;
    private static final int ID_SPEED_VALUE = 21;
    private static final int ID_SPEED_PLUS = 22;
    private static final int ID_DELAY_MINUS = 30;
    private static final int ID_DELAY_VALUE = 31;
    private static final int ID_DELAY_PLUS = 32;
    private static final int ID_DONE = 100;

    private final GuiScreen parent;

    private GuiButton btnEnabled;
    private GuiButton btnKey;
    private GuiButton btnDist;
    private GuiButton btnRestore;
    private GuiButton btnSpeed;
    private GuiButton btnDelay;
    private GuiButton btnFall;

    private boolean waitingForKey = false;

    public TellySettingsGui(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        int cx = this.width / 2;
        int y = Math.max(34, this.height / 6);

        btnEnabled = new GuiButton(ID_ENABLED, cx - 100, y, 200, 20, "");
        this.buttonList.add(btnEnabled);
        y += 24;

        btnKey = new GuiButton(ID_KEY, cx - 100, y, 200, 20, "");
        this.buttonList.add(btnKey);
        y += 24;

        this.buttonList.add(new GuiButton(ID_DIST_MINUS, cx - 100, y, 20, 20, "-"));
        btnDist = new GuiButton(ID_DIST_VALUE, cx - 78, y, 156, 20, "");
        this.buttonList.add(btnDist);
        this.buttonList.add(new GuiButton(ID_DIST_PLUS, cx + 80, y, 20, 20, "+"));
        y += 24;

        btnRestore = new GuiButton(ID_RESTORE, cx - 100, y, 200, 20, "");
        this.buttonList.add(btnRestore);
        y += 24;

        this.buttonList.add(new GuiButton(ID_SPEED_MINUS, cx - 100, y, 20, 20, "-"));
        btnSpeed = new GuiButton(ID_SPEED_VALUE, cx - 78, y, 156, 20, "");
        this.buttonList.add(btnSpeed);
        this.buttonList.add(new GuiButton(ID_SPEED_PLUS, cx + 80, y, 20, 20, "+"));
        y += 24;

        this.buttonList.add(new GuiButton(ID_DELAY_MINUS, cx - 100, y, 20, 20, "-"));
        btnDelay = new GuiButton(ID_DELAY_VALUE, cx - 78, y, 156, 20, "");
        this.buttonList.add(btnDelay);
        this.buttonList.add(new GuiButton(ID_DELAY_PLUS, cx + 80, y, 20, 20, "+"));
        y += 24;

        btnFall = new GuiButton(ID_FALL, cx - 100, y, 200, 20, "");
        this.buttonList.add(btnFall);
        y += 28;

        this.buttonList.add(new GuiButton(ID_DONE, cx - 100, y, 200, 20, "Done"));

        updateLabels();
    }

    private void updateLabels() {
        TellyConfig c = TellyMod.config;
        btnEnabled.displayString = "Auto Telly: " + (c.enabled ? "\u00a7aON" : "\u00a7cOFF");
        btnKey.displayString = waitingForKey
                ? "Activation key: > press a key <"
                : "Activation key: " + Keyboard.getKeyName(TellyMod.activateKey.getKeyCode());
        btnDist.displayString = "Start distance: " + (c.triggerDistance == 0 ? "instant" : c.triggerDistance + " blocks");
        btnRestore.displayString = "Restore camera on stop: " + (c.restoreCamera ? "\u00a7aON" : "\u00a7cOFF");
        btnSpeed.displayString = "Camera speed: " + Math.round(c.rotationSpeed) + " deg/tick";
        btnDelay.displayString = "Aim delay: " + c.placeDelay + " ticks";
        btnFall.displayString = "Stop when falling: " + (c.stopOnFall ? "\u00a7aON" : "\u00a7cOFF");
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        TellyConfig c = TellyMod.config;
        switch (button.id) {
            case ID_ENABLED:
                c.enabled = !c.enabled;
                break;
            case ID_KEY:
                waitingForKey = true;
                break;
            case ID_RESTORE:
                c.restoreCamera = !c.restoreCamera;
                break;
            case ID_FALL:
                c.stopOnFall = !c.stopOnFall;
                break;
            case ID_DIST_MINUS:
                c.triggerDistance = MathHelper.clamp_int(c.triggerDistance - 1, 0, 32);
                break;
            case ID_DIST_PLUS:
                c.triggerDistance = MathHelper.clamp_int(c.triggerDistance + 1, 0, 32);
                break;
            case ID_SPEED_MINUS:
                c.rotationSpeed = MathHelper.clamp_float(c.rotationSpeed - 10.0F, 5.0F, 180.0F);
                break;
            case ID_SPEED_PLUS:
                c.rotationSpeed = MathHelper.clamp_float(c.rotationSpeed + 10.0F, 5.0F, 180.0F);
                break;
            case ID_DELAY_MINUS:
                c.placeDelay = MathHelper.clamp_int(c.placeDelay - 1, 1, 4);
                break;
            case ID_DELAY_PLUS:
                c.placeDelay = MathHelper.clamp_int(c.placeDelay + 1, 1, 4);
                break;
            case ID_DONE:
                this.mc.displayGuiScreen(parent);
                return;
            default:
                break;
        }
        updateLabels();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (waitingForKey) {
            if (keyCode != Keyboard.KEY_ESCAPE) {
                TellyMod.activateKey.setKeyCode(keyCode);
                KeyBinding.resetKeyBindingArrayAndHash();
                this.mc.gameSettings.saveOptions();
            }
            waitingForKey = false;
            updateLabels();
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.mc.displayGuiScreen(parent);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.drawCenteredString(this.fontRendererObj, "\u00a76Telly Mod \u00a7fby DragonEus",
                this.width / 2, Math.max(34, this.height / 6) - 18, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void onGuiClosed() {
        TellyMod.config.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
