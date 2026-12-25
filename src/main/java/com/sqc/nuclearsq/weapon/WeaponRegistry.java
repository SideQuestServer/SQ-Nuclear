package com.sqc.nuclearsq.weapon;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WeaponRegistry {
    private WeaponRegistry() {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NuclearSQ.MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, NuclearSQ.MODID);

    private static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_SERIALIZER, NuclearSQ.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<WeaponRepairRecipe>> REPAIR = RECIPES.register("weapon_repair",
            () -> new SimpleCraftingRecipeSerializer<>(WeaponRepairRecipe::new));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WeaponParts>> PARTS = COMPONENTS.register("weapon_parts",
            () -> DataComponentType.<WeaponParts>builder().persistent(WeaponParts.CODEC).networkSynchronized(WeaponParts.STREAM_CODEC).build());
    public static final DeferredItem<WeaponItem> WEAPON = ITEMS.register("handmade_weapon_sqc",
            () -> new WeaponItem(new Item.Properties().durability(WeaponParts.DEFAULT.uses()).component(PARTS.get(), WeaponParts.DEFAULT)));
    public static final DeferredHolder<MenuType<?>, MenuType<WeaponBenchMenu>> MENU = MENUS.register("weapon_bench",
            () -> new MenuType<>(WeaponBenchMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownWeapon>> THROWN = ENTITIES.register("thrown_weapon",
            () -> EntityType.Builder.<ThrownWeapon>of(ThrownWeapon::new, MobCategory.MISC).sized(0.5f, 0.5f).eyeHeight(0.13f).clientTrackingRange(4).updateInterval(20).build("thrown_weapon"));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        ENTITIES.register(modBus);
        RECIPES.register(modBus);
        modBus.addListener(WeaponRegistry::payloads);
    }

    public static List<ItemStack> examples() {
        return WeaponParts.EXAMPLES.stream().map(WeaponItem::make).toList();
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(WeaponAttackPayload.TYPE, WeaponAttackPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (payload.skill()) WeaponCombat.skill((ServerPlayer) ctx.player());
                    else WeaponCombat.attack((ServerPlayer) ctx.player());
                }));
        event.registrar("1").playToClient(WeaponSwingPayload.TYPE, WeaponSwingPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.weapon.client.WeaponClient.swing(payload)));
    }
}
