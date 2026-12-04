package com.sqc.nuclearsq.crane.client;

import java.util.UUID;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.crane.CraneControlPayload;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;
import com.sqc.nuclearsq.crane.CraneRemoteItem;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class CraneKeys {
    private CraneKeys() {}

    private static final String CAT = "key.categories.nuclearsq";
    private static final KeyMapping[][] AXES = {
            {key("crane_bridge_back", GLFW.GLFW_KEY_DOWN), key("crane_bridge_fwd", GLFW.GLFW_KEY_UP)},
            {key("crane_trolley_left", GLFW.GLFW_KEY_LEFT), key("crane_trolley_right", GLFW.GLFW_KEY_RIGHT)},
            {key("crane_hook_up", GLFW.GLFW_KEY_PAGE_UP), key("crane_hook_down", GLFW.GLFW_KEY_PAGE_DOWN)}};
    private static final KeyMapping GRAB = key("crane_grab", GLFW.GLFW_KEY_G);
    private static final KeyMapping MODE = key("crane_mode", GLFW.GLFW_KEY_LEFT_ALT);
    static final KeyMapping[] ALL = {AXES[0][0], AXES[0][1], AXES[1][0], AXES[1][1], AXES[2][0], AXES[2][1], GRAB, MODE};
    private static final int[] LAST = new int[3];
    private static UUID lastId;
    private static int ticks;
    private static boolean spaceDown;

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key." + NuclearSQ.MODID + "." + name, InputConstants.Type.KEYSYM, code, CAT);
    }

    private static boolean down(long win, KeyMapping k) {
        InputConstants.Key key = k.getKey();
        return key.getType() == InputConstants.Type.KEYSYM && key.getValue() != InputConstants.UNKNOWN.getValue() && InputConstants.isKeyDown(win, key.getValue());
    }

    private static void send(UUID id, int axis, int dir) {
        PacketDistributor.sendToServer(new CraneControlPayload(id, axis, dir));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        UUID id = null;
        if (mc.player != null) for (InteractionHand h : InteractionHand.values()) {
            UUID l = CraneRemoteItem.linked(mc.player.getItemInHand(h));
            if (l != null) {
                id = l;
                break;
            }
        }
        if (id == null) id = CraneHud.active();
        boolean active = id != null && mc.screen == null;
        ticks++;
        long win = mc.getWindow().getWindow();
        boolean ctrl = active && (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_LEFT_CONTROL) || InputConstants.isKeyDown(win, GLFW.GLFW_KEY_RIGHT_CONTROL));
        int ctrlHook = ctrl ? (down(win, AXES[0][0]) ? 1 : 0) - (down(win, AXES[0][1]) ? 1 : 0) : 0;
        for (int a = 0; a < 3; a++) {
            int d = active ? (AXES[a][1].isDown() ? 1 : 0) - (AXES[a][0].isDown() ? 1 : 0) : 0;
            if (a == 0 && ctrl) d = 0;
            if (a == 2 && d == 0) d = ctrlHook;
            if (d != LAST[a] || d != 0 && ticks % 5 == 0) {
                UUID target = d != 0 ? id : lastId;
                if (target != null) send(target, a, d);
                LAST[a] = d;
            }
        }
        boolean space = active && InputConstants.isKeyDown(win, GLFW.GLFW_KEY_SPACE);
        if (space && !spaceDown) send(id, CraneEndBlockEntity.GRAB, 1);
        spaceDown = space;
        while (GRAB.consumeClick()) if (active) send(id, CraneEndBlockEntity.GRAB, 1);
        while (MODE.consumeClick()) if (active) send(id, CraneEndBlockEntity.MODE, 1);
        if (id != null) lastId = id;
    }
}
