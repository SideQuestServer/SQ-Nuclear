package com.sqc.nuclearsq.data;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TextDisplayBlockEntity extends BlockEntity {
    public static final int PERIOD = 20, MAX_TEXT = 256, MAX_LINES = 16, FONTS = 4, SIZES = 6, BGS = 17, SCREEN_BG = 16;
    public static final int MODE_FIXED = 0, MODE_SCROLL = 1, SOURCE_TEXT = 0, SOURCE_NET = 1;
    public static final float[] SCALE = {0.4f, 0.6f, 0.9f, 1.3f, 1.8f, 2.5f};
    private static final ResourceLocation UNIFORM = ResourceLocation.withDefaultNamespace("uniform");

    private String text = "";
    private int mode = MODE_FIXED, source = SOURCE_TEXT, fg = DyeColor.LIME.getId(), bg = SCREEN_BG, font = 0, size = 2;
    private List<Component> lines = List.of();
    private boolean net;
    private CompoundTag lastSync = new CompoundTag();

    public TextDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(DataRegistry.TEXT_DISPLAY_BE.get(), pos, state);
    }

    public String text() { return text; }
    public int mode() { return mode; }
    public int source() { return source; }
    public int fg() { return fg; }
    public int bg() { return bg; }
    public int font() { return font; }
    public int size() { return size; }
    public boolean net() { return net; }

    public int fgColor() {
        return 0xFF000000 | DyeColor.byId(fg).getTextColor();
    }

    public int bgColor() {
        if (bg >= 16) return 0xFF040A06;
        int c = DyeColor.byId(bg).getTextureDiffuseColor();
        return 0xFF000000 | (int) (((c >> 16) & 0xFF) * 0.55f) << 16 | (int) (((c >> 8) & 0xFF) * 0.55f) << 8 | (int) ((c & 0xFF) * 0.55f);
    }

    public Style style() {
        return switch (font) {
            case 1 -> Style.EMPTY.withFont(UNIFORM);
            case 2 -> Style.EMPTY.withBold(true);
            case 3 -> Style.EMPTY.withItalic(true);
            default -> Style.EMPTY;
        };
    }

    public static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < MAX_TEXT; i++) {
            char c = s.charAt(i);
            if (c >= 32 && c != 127 && c != '§') b.append(c);
        }
        return b.toString();
    }

    public List<Component> shown() {
        if (source == SOURCE_NET) return lines;
        List<Component> out = new ArrayList<>();
        if (text.isEmpty()) return out;
        for (String part : text.split("\\|", -1)) {
            if (out.size() >= MAX_LINES) break;
            out.add(Component.literal(part.strip()));
        }
        return out;
    }

    public void setText(String s) {
        text = clean(s);
        if (source != SOURCE_TEXT) source = SOURCE_TEXT;
        sync();
    }

    public void setMode(int m) {
        mode = Mth.clamp(m, 0, 1);
        sync();
    }

    public void setFg(int c) {
        fg = Mth.clamp(c, 0, 15);
        sync();
    }

    public void setBg(int c) {
        bg = Mth.clamp(c, 0, BGS - 1);
        sync();
    }

    public void setFont(int f) {
        font = Mth.clamp(f, 0, FONTS - 1);
        sync();
    }

    public void setSize(int s) {
        size = Mth.clamp(s, 0, SIZES - 1);
        sync();
    }

    public void cycle(int row, int dir) {
        switch (row) {
            case 0 -> mode = Math.floorMod(mode + dir, 2);
            case 1 -> source = Math.floorMod(source + dir, 2);
            case 2 -> fg = Math.floorMod(fg + dir, 16);
            case 3 -> bg = Math.floorMod(bg + dir, BGS);
            case 4 -> font = Math.floorMod(font + dir, FONTS);
            case 5 -> size = Math.floorMod(size + dir, SIZES);
            default -> {
                return;
            }
        }
        refresh();
        sync();
    }

    public static List<Component> messages(List<DataSource> list) {
        List<Component> out = new ArrayList<>();
        for (int want : new int[] {DataSource.ALARM, DataSource.WARN}) {
            for (DataSource s : list) {
                if (out.size() >= MAX_LINES) return out;
                if (s.state() == want) out.add(Component.empty().append(s.name()).append(": ").append(s.stateText()));
            }
        }
        if (out.isEmpty() && !list.isEmpty()) out.add(Component.translatable("data.nuclearsq.text_display.all_ok"));
        return out;
    }

    public void serverTick() {
        if (level == null || source != SOURCE_NET || level.getGameTime() % PERIOD != Math.floorMod(worldPosition.asLong(), PERIOD)) return;
        if (!TextDisplayBlock.layout(level, worldPosition).origin().equals(worldPosition)) return;
        refresh();
        sync();
    }

    public void refresh() {
        if (level == null) return;
        if (source != SOURCE_NET) {
            net = false;
            lines = List.of();
            return;
        }
        List<DataSource> list = DataNet.scan(level, TextDisplayBlock.layout(level, worldPosition).cells());
        net = !list.isEmpty();
        lines = messages(list);
    }

    private void sync() {
        if (level == null || level.isClientSide) return;
        CompoundTag tag = new CompoundTag();
        write(tag, level.registryAccess());
        if (tag.equals(lastSync)) return;
        lastSync = tag;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("text", text);
        tag.putByte("mode", (byte) mode);
        tag.putByte("source", (byte) source);
        tag.putByte("fg", (byte) fg);
        tag.putByte("bg", (byte) bg);
        tag.putByte("font", (byte) font);
        tag.putByte("size", (byte) size);
        tag.putBoolean("net", net);
        ListTag l = new ListTag();
        for (Component c : lines) {
            CompoundTag e = new CompoundTag();
            e.putString("t", Component.Serializer.toJson(c, registries));
            l.add(e);
        }
        tag.put("lines", l);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        text = clean(tag.getString("text"));
        mode = Mth.clamp(tag.getByte("mode"), 0, 1);
        source = Mth.clamp(tag.getByte("source"), 0, 1);
        fg = tag.contains("fg") ? Mth.clamp(tag.getByte("fg"), 0, 15) : DyeColor.LIME.getId();
        bg = tag.contains("bg") ? Mth.clamp(tag.getByte("bg"), 0, BGS - 1) : SCREEN_BG;
        font = Mth.clamp(tag.getByte("font"), 0, FONTS - 1);
        size = tag.contains("size") ? Mth.clamp(tag.getByte("size"), 0, SIZES - 1) : 2;
        net = tag.getBoolean("net");
        List<Component> out = new ArrayList<>();
        for (Tag t : tag.getList("lines", Tag.TAG_COMPOUND)) out.add(DataInstrumentBlockEntity.json(((CompoundTag) t).getString("t"), registries));
        lines = out;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
