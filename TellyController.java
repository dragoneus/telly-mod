package com.dragoneus.tellymod;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Auto Telly logic.
 *
 * OFF   -> nothing happens.
 * ARMED -> activated, counting blocks travelled from the start point (player moves manually).
 * TELLY -> mod holds forward/sprint/jump, aims the camera at the support block and places blocks.
 */
public class TellyController {

    public enum State { OFF, ARMED, TELLY }

    private static final double MAX_REACH = 4.0D;

    private final Minecraft mc = Minecraft.getMinecraft();

    private State state = State.OFF;
    private EntityPlayerSP lastPlayer;

    private double startX;
    private double startZ;
    private double travelled;

    private float savedYaw;
    private float savedPitch;
    private float runYaw;
    private float runPitch;

    private int airTicks;
    private int baseY;
    private boolean aimedLastTick;
    private boolean keysForced;
    private int placedCount;
    private String debug = "";
    private String failReason = "";

    private static final class Placement {
        final BlockPos neighbor;
        final EnumFacing face;
        final Vec3 hit;

        Placement(BlockPos neighbor, EnumFacing face, Vec3 hit) {
            this.neighbor = neighbor;
            this.face = face;
            this.hit = hit;
        }
    }

    // ------------------------------------------------------------------ events

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            tick();
        } catch (Throwable t) {
            TellyMod.LOGGER.error("Auto Telly error, stopping", t);
            try {
                stop(true, "Error, Auto Telly stopped (see log)");
            } catch (Throwable ignored) {
                state = State.OFF;
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (state != State.OFF) {
            stop(false, null);
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        if (mc.thePlayer == null || mc.gameSettings.showDebugInfo) {
            return;
        }

        String title = "\u00a76Telly Mod \u00a7fby DragonEus";
        String status;
        if (!TellyMod.config.enabled) {
            status = "\u00a77Auto Telly: \u00a78DISABLED";
        } else if (state == State.OFF) {
            status = "\u00a77Auto Telly: \u00a7cOFF";
        } else if (state == State.ARMED) {
            status = "\u00a77Auto Telly: \u00a7eARMED \u00a7f" + String.format("%.1f", travelled)
                    + "/" + TellyMod.config.triggerDistance + " blocks";
        } else {
            status = "\u00a77Auto Telly: \u00a7aON \u00a77(" + placedCount + " blocks)";
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        FontRenderer fr = mc.fontRendererObj;
        int w = Math.max(fr.getStringWidth(title), fr.getStringWidth(status));
        int x = 6;
        int y = 6;
        String line3 = (state == State.TELLY) ? "\u00a77" + debug : null;
        if (line3 != null) {
            w = Math.max(w, fr.getStringWidth(line3));
        }
        int lines = (line3 != null) ? 3 : 2;
        Gui.drawRect(x - 3, y - 3, x + w + 3, y + lines * 10 + 1, 0x80000000);
        fr.drawStringWithShadow(title, x, y, 0xFFFFFF);
        fr.drawStringWithShadow(status, x, y + 10, 0xFFFFFF);
        if (line3 != null) {
            fr.drawStringWithShadow(line3, x, y + 20, 0xFFFFFF);
        }
    }

    // -------------------------------------------------------------------- tick

    private void tick() {
        EntityPlayerSP p = mc.thePlayer;
        TellyConfig cfg = TellyMod.config;

        if (p == null || mc.theWorld == null) {
            if (state != State.OFF) {
                stop(false, null);
            }
            lastPlayer = null;
            return;
        }

        // New player entity = world change / respawn / reconnect.
        if (p != lastPlayer) {
            if (state != State.OFF) {
                stop(false, null);
            }
            lastPlayer = p;
            chat(p, "Telly Mod by DragonEus loaded. "
                    + Keyboard.getKeyName(TellyMod.activateKey.getKeyCode()) + " = on/off, "
                    + Keyboard.getKeyName(TellyMod.settingsKey.getKeyCode()) + " = settings");
        }

        // While any GUI is open: give control back, discard queued key presses.
        if (mc.currentScreen != null) {
            while (TellyMod.activateKey.isPressed()) {
                // drain
            }
            while (TellyMod.settingsKey.isPressed()) {
                // drain
            }
            if (state == State.TELLY) {
                releaseKeys();
                aimedLastTick = false;
            }
            return;
        }

        if (TellyMod.settingsKey.isPressed()) {
            mc.displayGuiScreen(new TellySettingsGui(null));
            return;
        }

        if (TellyMod.activateKey.isPressed()) {
            if (state == State.OFF) {
                if (!cfg.enabled) {
                    chat(p, "Auto Telly is disabled in settings");
                } else {
                    start(p);
                }
            } else {
                stop(true, "Auto Telly OFF");
            }
        }

        if (state == State.OFF) {
            return;
        }

        if (!cfg.enabled) {
            stop(true, "Auto Telly disabled");
            return;
        }
        if (p.isDead || p.getHealth() <= 0.0F) {
            stop(false, null);
            return;
        }
        if (p.capabilities.isFlying || p.isInWater() || p.isInLava() || p.isOnLadder() || p.isRiding()) {
            stop(true, "Auto Telly stopped");
            return;
        }

        if (state == State.ARMED) {
            tickArmed(p, cfg);
        } else {
            tickTelly(p, cfg);
        }
    }

    private void tickArmed(EntityPlayerSP p, TellyConfig cfg) {
        double dx = p.posX - startX;
        double dz = p.posZ - startZ;
        travelled = Math.sqrt(dx * dx + dz * dz);

        if (travelled >= cfg.triggerDistance) {
            if (!hasBlocks(p)) {
                stop(false, "No blocks in hotbar");
                return;
            }
            runYaw = p.rotationYaw;
            runPitch = p.rotationPitch;
            airTicks = 0;
            baseY = MathHelper.floor_double(p.posY + 0.001D) - 1;
            aimedLastTick = false;
            placedCount = 0;
            state = State.TELLY;
        }
    }

    private void tickTelly(EntityPlayerSP p, TellyConfig cfg) {
        if (cfg.stopOnFall && p.fallDistance >= 3.5F) {
            stop(true, "Falling - Auto Telly stopped");
            return;
        }

        forceKeys();

        if (p.onGround) {
            airTicks = 0;
            baseY = MathHelper.floor_double(p.posY + 0.001D) - 1;
        } else {
            airTicks++;
        }

        Placement placement = null;
        if (!p.onGround && airTicks >= cfg.placeDelay) {
            if (!hasBlocks(p)) {
                stop(true, "No blocks left");
                return;
            }
            placement = findPlacement(p);
        }

        if (p.onGround) {
            debug = "on ground, jumping";
        } else if (airTicks < cfg.placeDelay) {
            debug = "in air, waiting";
        } else if (placement == null) {
            debug = failReason;
        }

        float wantYaw = runYaw;
        float wantPitch = runPitch;
        if (placement != null) {
            float[] rot = rotationsTo(p, placement.hit);
            wantYaw = rot[0];
            wantPitch = rot[1];
        }

        boolean reached = rotateToward(p, wantYaw, wantPitch, cfg.rotationSpeed);

        if (placement != null) {
            debug = reached ? (aimedLastTick ? "placing block" : "aimed, placing next tick") : "aiming camera";
        }

        // Place only after the aimed rotation has already been sent to the server for one tick.
        if (placement != null && reached && aimedLastTick) {
            placeBlock(p, placement);
        }
        aimedLastTick = placement != null && reached;
    }

    // ---------------------------------------------------------- start / stop

    private void start(EntityPlayerSP p) {
        startX = p.posX;
        startZ = p.posZ;
        travelled = 0.0D;
        savedYaw = p.rotationYaw;
        savedPitch = p.rotationPitch;
        placedCount = 0;
        aimedLastTick = false;
        state = State.ARMED;
        chat(p, "Auto Telly ON - starts after " + TellyMod.config.triggerDistance + " blocks");
    }

    private void stop(boolean restoreCamera, String message) {
        EntityPlayerSP p = mc.thePlayer;
        State old = state;
        state = State.OFF;
        aimedLastTick = false;
        airTicks = 0;
        releaseKeys();

        if (p != null) {
            if (old == State.TELLY && restoreCamera && TellyMod.config.restoreCamera) {
                p.rotationYaw = savedYaw;
                p.prevRotationYaw = savedYaw;
                p.rotationPitch = savedPitch;
                p.prevRotationPitch = savedPitch;
            }
            if (message != null) {
                chat(p, message);
            }
        }
    }

    // ------------------------------------------------------------------ keys

    private void forceKeys() {
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), true);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), true);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), true);
        keysForced = true;
    }

    private void releaseKeys() {
        if (!keysForced) {
            return;
        }
        restoreKey(mc.gameSettings.keyBindForward);
        restoreKey(mc.gameSettings.keyBindSprint);
        restoreKey(mc.gameSettings.keyBindJump);
        keysForced = false;
    }

    private static void restoreKey(KeyBinding kb) {
        int code = kb.getKeyCode();
        KeyBinding.setKeyBindState(code, physicallyDown(code));
    }

    private static boolean physicallyDown(int code) {
        try {
            if (code < 0) {
                return Mouse.isButtonDown(code + 100);
            }
            return code > 0 && Keyboard.isKeyDown(code);
        } catch (Exception ex) {
            return false;
        }
    }

    // ------------------------------------------------------- aiming / placing

    private Placement findPlacement(EntityPlayerSP p) {
        BlockPos target = new BlockPos(MathHelper.floor_double(p.posX), baseY, MathHelper.floor_double(p.posZ));
        if (!isReplaceable(target)) {
            failReason = "floor below you is solid (nothing to place)";
            return null;
        }

        double rad = Math.toRadians(runYaw);
        double dirX = -Math.sin(rad);
        double dirZ = Math.cos(rad);
        Vec3 eye = p.getPositionEyes(1.0F);

        Placement best = null;
        double bestScore = Double.MAX_VALUE;

        for (EnumFacing side : EnumFacing.values()) {
            if (side == EnumFacing.UP) {
                continue;
            }
            BlockPos neighbor = target.offset(side);
            if (!isSolidSupport(neighbor)) {
                continue;
            }
            EnumFacing face = side.getOpposite();
            Vec3 hit = new Vec3(
                    neighbor.getX() + 0.5D + face.getFrontOffsetX() * 0.5D,
                    neighbor.getY() + 0.5D + face.getFrontOffsetY() * 0.5D,
                    neighbor.getZ() + 0.5D + face.getFrontOffsetZ() * 0.5D);
            if (eye.distanceTo(hit) > MAX_REACH) {
                continue;
            }
            // Prefer the block behind us, then sides, then below, then in front.
            double score = (side == EnumFacing.DOWN)
                    ? 0.5D
                    : (side.getFrontOffsetX() * dirX + side.getFrontOffsetZ() * dirZ);
            if (score < bestScore) {
                bestScore = score;
                best = new Placement(neighbor, face, hit);
            }
        }
        if (best == null) {
            failReason = "gap below, but no solid block next to it in reach";
        }
        return best;
    }

    private boolean isReplaceable(BlockPos pos) {
        Block block = mc.theWorld.getBlockState(pos).getBlock();
        return block.getMaterial().isReplaceable();
    }

    private boolean isSolidSupport(BlockPos pos) {
        Block block = mc.theWorld.getBlockState(pos).getBlock();
        return block.getMaterial().isSolid() && isFullBlock(block);
    }

    private float[] rotationsTo(EntityPlayerSP p, Vec3 hit) {
        Vec3 eye = p.getPositionEyes(1.0F);
        double dx = hit.xCoord - eye.xCoord;
        double dy = hit.yCoord - eye.yCoord;
        double dz = hit.zCoord - eye.zCoord;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        pitch = MathHelper.clamp_float(pitch, -90.0F, 90.0F);
        return new float[] { yaw, pitch };
    }

    /** Moves the camera towards the wanted angles. Returns true if they were reached this tick. */
    private boolean rotateToward(EntityPlayerSP p, float wantYaw, float wantPitch, float speed) {
        float dYaw = MathHelper.wrapAngleTo180_float(wantYaw - p.rotationYaw);
        float dPitch = wantPitch - p.rotationPitch;

        boolean yawDone = Math.abs(dYaw) <= speed;
        boolean pitchDone = Math.abs(dPitch) <= speed;

        p.rotationYaw += yawDone ? dYaw : Math.signum(dYaw) * speed;
        p.rotationPitch += pitchDone ? dPitch : Math.signum(dPitch) * speed;
        p.rotationPitch = MathHelper.clamp_float(p.rotationPitch, -90.0F, 90.0F);

        return yawDone && pitchDone;
    }

    private void placeBlock(EntityPlayerSP p, Placement placement) {
        ItemStack held = ensureBlockInHand(p);
        if (held == null) {
            return;
        }
        if (mc.playerController.onPlayerRightClick(p, mc.theWorld, held,
                placement.neighbor, placement.face, placement.hit)) {
            p.swingItem();
            placedCount++;
            debug = "placed block #" + placedCount;
        }
    }

    // ---------------------------------------------------------------- blocks

    private static boolean isFullBlock(Block block) {
        return block.isFullCube() || block instanceof BlockGlass || block instanceof BlockStainedGlass;
    }

    private static boolean isBuildBlock(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0 || !(stack.getItem() instanceof ItemBlock)) {
            return false;
        }
        Block block = ((ItemBlock) stack.getItem()).getBlock();
        return isFullBlock(block) && !(block instanceof BlockFalling) && !(block instanceof ITileEntityProvider);
    }

    private boolean hasBlocks(EntityPlayerSP p) {
        for (int i = 0; i < 9; i++) {
            if (isBuildBlock(p.inventory.mainInventory[i])) {
                return true;
            }
        }
        return false;
    }

    private ItemStack ensureBlockInHand(EntityPlayerSP p) {
        ItemStack current = p.getHeldItem();
        if (isBuildBlock(current)) {
            return current;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack stack = p.inventory.mainInventory[i];
            if (isBuildBlock(stack)) {
                p.inventory.currentItem = i;
                return stack;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ misc

    private static void chat(EntityPlayerSP p, String message) {
        p.addChatMessage(new ChatComponentText("\u00a76[Telly] \u00a7f" + message));
    }

    public State getState() {
        return state;
    }
}
