package com.sqc.nuclearsq.compat.cc;

import com.sqc.nuclearsq.data.TextDisplayBlock;
import com.sqc.nuclearsq.data.TextDisplayBlockEntity;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;

public class TextDisplayPeripheral implements IPeripheral {
    private final Level level;
    private final BlockPos pos;

    public TextDisplayPeripheral(Level level, BlockPos pos) {
        this.level = level;
        this.pos = pos.immutable();
    }

    @Override
    public String getType() {
        return "sqc_text_display";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof TextDisplayPeripheral p && p.level == level && p.pos.equals(pos);
    }

    private TextDisplayBlockEntity be() throws LuaException {
        if (level.getBlockEntity(TextDisplayBlock.layout(level, pos).origin()) instanceof TextDisplayBlockEntity be) return be;
        throw new LuaException("text display is gone");
    }

    private static int color(String name) throws LuaException {
        DyeColor c = DyeColor.byName(name, null);
        if (c == null) throw new LuaException("unknown color " + name);
        return c.getId();
    }

    @LuaFunction(mainThread = true)
    public final void setText(String text) throws LuaException {
        be().setText(text);
    }

    @LuaFunction(mainThread = true)
    public final String getText() throws LuaException {
        return be().text();
    }

    @LuaFunction(mainThread = true)
    public final void setScrolling(boolean on) throws LuaException {
        be().setMode(on ? TextDisplayBlockEntity.MODE_SCROLL : TextDisplayBlockEntity.MODE_FIXED);
    }

    @LuaFunction(mainThread = true)
    public final boolean isScrolling() throws LuaException {
        return be().mode() == TextDisplayBlockEntity.MODE_SCROLL;
    }

    @LuaFunction(mainThread = true)
    public final void setTextColor(String name) throws LuaException {
        be().setFg(color(name));
    }

    @LuaFunction(mainThread = true)
    public final void setBackgroundColor(String name) throws LuaException {
        be().setBg(name.equals("screen") ? TextDisplayBlockEntity.SCREEN_BG : color(name));
    }

    @LuaFunction(mainThread = true)
    public final void setFont(int font) throws LuaException {
        if (font < 1 || font > TextDisplayBlockEntity.FONTS) throw new LuaException("font must be 1 to " + TextDisplayBlockEntity.FONTS);
        be().setFont(font - 1);
    }

    @LuaFunction(mainThread = true)
    public final void setTextScale(int size) throws LuaException {
        if (size < 1 || size > TextDisplayBlockEntity.SIZES) throw new LuaException("size must be 1 to " + TextDisplayBlockEntity.SIZES);
        be().setSize(size - 1);
    }
}
