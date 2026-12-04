package com.sqc.nuclearsq.quarry;

import javax.annotation.Nullable;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class QuarryModuleItem extends Item {
    public final QuarryModule kind;

    public QuarryModuleItem(QuarryModule kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Nullable
    public static QuarryModule kindOf(ItemStack stack) {
        return stack.getItem() instanceof QuarryModuleItem m ? m.kind : null;
    }
}
