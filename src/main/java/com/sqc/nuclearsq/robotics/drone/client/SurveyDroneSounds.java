package com.sqc.nuclearsq.robotics.drone.client;

import java.util.HashMap;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.client.MachineSounds;
import com.sqc.nuclearsq.registry.ModSounds;
import com.sqc.nuclearsq.robotics.drone.SurveyDroneEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class SurveyDroneSounds {
    private SurveyDroneSounds() {}

    private static final float RANGE = 32, OUTSIDE = 0.7f, ON_BOARD = 0.25f;
    private static final Map<Integer, Loop> PLAYING = new HashMap<>();

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            PLAYING.clear();
            return;
        }
        if (mc.level.getGameTime() % 5 != 0 || mc.isPaused()) return;
        PLAYING.values().removeIf(l -> l.isStopped() || l.age > 20 && !mc.getSoundManager().isActive(l));
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof SurveyDroneEntity d) || !d.flying() || PLAYING.containsKey(d.getId())) continue;
            if (ear(mc).distanceTo(d.position()) > RANGE) continue;
            Loop l = new Loop(d);
            PLAYING.put(d.getId(), l);
            mc.getSoundManager().play(l);
        }
    }

    private static Vec3 ear(Minecraft mc) {
        return mc.gameRenderer.getMainCamera().getPosition();
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private final SurveyDroneEntity drone;
        private float damp = 1f, dampWant = 1f;
        private int age;

        Loop(SurveyDroneEntity drone) {
            super(ModSounds.SURVEY_DRONE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.drone = drone;
            looping = true;
            delay = 0;
            volume = 0.001f;
            attenuation = SoundInstance.Attenuation.NONE;
            x = drone.getX();
            y = drone.getY();
            z = drone.getZ();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            Vec3 ear = ear(mc);
            double dist = ear.distanceTo(drone.position());
            if (drone.isRemoved() || drone.level() != mc.level || dist > RANGE + 8 || !drone.flying() && drone.rev < 0.03f) {
                stop();
                return;
            }
            boolean onBoard = mc.getCameraEntity() == drone;
            x = drone.getX();
            y = drone.getY() + 0.2;
            z = drone.getZ();
            if (age++ % 10 == 0) dampWant = onBoard ? 1f : Math.max(0.2f, 1f / (1f + 0.8f * MachineSounds.walls(mc.level, ear, new Vec3(x, y, z))));
            damp += (dampWant - damp) * 0.15f;
            float near = onBoard ? 1f : (float) Math.max(0, 1 - dist / RANGE);
            volume = Math.max(0.001f, drone.rev * near * near * damp * (onBoard ? ON_BOARD : OUTSIDE) * (0.85f + 0.15f * drone.load));
            pitch = 0.55f + 0.45f * drone.rev + 0.22f * drone.load;
        }
    }
}
