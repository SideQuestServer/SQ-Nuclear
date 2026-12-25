package com.sqc.nuclearsq.undead;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public class CorpseBlockEntity extends BlockEntity {
    public static final int TYPES = 31;

    private int type;
    private boolean searched;

    public CorpseBlockEntity(BlockPos pos, BlockState state) {
        super(UndeadRegistry.CORPSE_BE.get(), pos, state);
        if (state.getBlock() instanceof CorpseBlock c) type = c.first;
    }

    public int type() {
        return type;
    }

    public void setType(int type) {
        this.type = Mth.clamp(type, 0, TYPES - 1);
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    public static ResourceKey<LootTable> table(int type) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "corpse/" + type));
    }

    public int loot(ServerLevel level, Player player) {
        if (searched) return -1;
        searched = true;
        setChanged();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition)).withParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player.getLuck()).create(LootContextParamSets.CHEST);
        int n = 0;
        for (ItemStack s : level.getServer().reloadableRegistries().getLootTable(table(type)).getRandomItems(params)) {
            Block.popResource(level, worldPosition, s);
            n++;
        }
        return n;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putByte("Type", (byte) type);
        tag.putBoolean("Searched", searched);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        if (tag.contains("Type")) type = Mth.clamp(tag.getByte("Type"), 0, TYPES - 1);
        searched = tag.getBoolean("Searched");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = new CompoundTag();
        tag.putByte("Type", (byte) type);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
