package com.sqc.nuclearsq.weapon;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class ToolCombat {
    private ToolCombat() {}

    private static final int SLACK = 2;

    public static boolean timed(Player p) {
        ItemStack stack = p.getMainHandItem();
        return !(p instanceof FakePlayer) && !(stack.getItem() instanceof WeaponItem) && (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES));
    }

    public static int pause(Player p) {
        AttributeInstance speed = p.getAttribute(Attributes.ATTACK_SPEED);
        double[] flat = {speed.getBaseValue(), speed.getBaseValue()};
        for (AttributeModifier m : speed.getModifiers()) {
            if (m.operation() != AttributeModifier.Operation.ADD_VALUE) continue;
            flat[0] += m.amount();
            if (!m.is(Item.BASE_ATTACK_SPEED_ID)) flat[1] += m.amount();
        }
        p.getMainHandItem().forEachModifier(EquipmentSlot.MAINHAND, (a, m) -> {
            if (a.is(Attributes.ATTACK_SPEED) && m.is(Item.BASE_ATTACK_SPEED_ID)) flat[1] += m.amount();
        });
        double now = flat[0] <= 0 ? flat[1] : speed.getValue() / flat[0] * flat[1];
        return (int) Math.clamp(Math.round(20 / Math.max(now, 0.1)), 11, 100);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(AttackEntityEvent event) {
        Player p = event.getEntity();
        if (p.level().isClientSide || !timed(p)) return;
        if (WeaponSkills.stunned(p) || !WeaponCombat.claim(p, pause(p), SLACK)) event.setCanceled(true);
    }
}
