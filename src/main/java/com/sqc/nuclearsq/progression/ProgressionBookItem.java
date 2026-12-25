package com.sqc.nuclearsq.progression;

import com.sqc.nuclearsq.progression.client.ProgressionClient;

import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;

public class ProgressionBookItem extends Item {
    private final String page;

    public ProgressionBookItem(Properties props) {
        this(props, null);
    }

    public ProgressionBookItem(Properties props, String page) {
        super(props);
        this.page = page;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            if (page == null) ProgressionClient.open();
            else ProgressionClient.openPage(page);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
