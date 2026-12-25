package com.sqc.nuclearsq.weapon;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

public record WeaponParts(Handle handle, Head head, Binding binding, Extra extra) {
    public static final WeaponParts DEFAULT = new WeaponParts(Handle.WOOD, Head.CLUB, Binding.LEATHER, Extra.NONE);
    public static final List<WeaponParts> EXAMPLES = List.of(
            new WeaponParts(Handle.WOOD, Head.CLUB, Binding.LEATHER, Extra.NAILS), new WeaponParts(Handle.PIPE, Head.SAW, Binding.TAPE, Extra.NONE),
            new WeaponParts(Handle.CLADDING, Head.TIP, Binding.WIRE, Extra.NONE), new WeaponParts(Handle.PIPE, Head.GEAR, Binding.LEATHER, Extra.NONE),
            new WeaponParts(Handle.REBAR, Head.CONCRETE, Binding.TAPE, Extra.NONE), new WeaponParts(Handle.SHORT, Head.BLADE, Binding.LEATHER, Extra.NONE),
            new WeaponParts(Handle.WOOD, Head.CHAIN, Binding.LEATHER, Extra.NONE), new WeaponParts(Handle.SHORT, Head.SHARD, Binding.CLOTH, Extra.NONE));

    private static <T extends WeaponPart> Codec<T> codec(T[] values) {
        return Codec.STRING.xmap(s -> {
            for (T v : values) if (v.id().equals(s)) return v;
            return values[0];
        }, WeaponPart::id);
    }

    public static final Codec<WeaponParts> CODEC = RecordCodecBuilder.create(i -> i.group(
            codec(Handle.values()).fieldOf("handle").forGetter(WeaponParts::handle),
            codec(Head.values()).fieldOf("head").forGetter(WeaponParts::head),
            codec(Binding.values()).fieldOf("binding").forGetter(WeaponParts::binding),
            codec(Extra.values()).fieldOf("extra").forGetter(WeaponParts::extra)).apply(i, WeaponParts::new));
    public static final StreamCodec<ByteBuf, WeaponParts> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(WeaponParts::unpack, WeaponParts::pack);

    public int pack() {
        return handle.ordinal() | head.ordinal() << 4 | binding.ordinal() << 8 | extra.ordinal() << 12;
    }

    public static WeaponParts unpack(int v) {
        return new WeaponParts(at(Handle.values(), v), at(Head.values(), v >> 4), at(Binding.values(), v >> 8), at(Extra.values(), v >> 12));
    }

    private static <T> T at(T[] values, int i) {
        return values[Math.min(i & 15, values.length - 1)];
    }

    public static WeaponPart[] options(int kind) {
        return switch (kind) {
            case 0 -> Handle.values();
            case 1 -> Head.values();
            case 2 -> Binding.values();
            default -> Extra.values();
        };
    }

    public WeaponPart part(int kind) {
        return switch (kind) {
            case 0 -> handle;
            case 1 -> head;
            case 2 -> binding;
            default -> extra;
        };
    }

    public int damage() {
        return stat(Math.round(hit() / 1.6f));
    }

    public float hit() {
        return (handle.damage() + head.damage() + binding.damage() + 0.5f * extra.damage()) * head.power(handle) * (1 + 0.055f * Math.max(0, pause() - 16));
    }

    public int speed() {
        return stat(handle.speed() + head.speed() + binding.speed() + extra.speed());
    }

    public int reach() {
        return stat(handle.reach() + head.reach() + binding.reach() + extra.reach());
    }

    public int durability() {
        return stat(handle.durability() + head.durability() + binding.durability() + extra.durability());
    }

    private static int stat(int v) {
        return Mth.clamp(v, 1, 10);
    }

    public int uses() {
        return 40 + 40 * durability();
    }

    public float blocks() {
        return 2.3f + 0.22f * reach();
    }

    public int pause() {
        return Math.max(11, Math.round(20 / (0.62f + 0.12f * speed())));
    }

    public float push() {
        int over = pause() - 11;
        return 0.1f + 0.0045f * over * over + (extra == Extra.WEIGHT ? 0.3f : 0);
    }

    public float rate(int swing) {
        WeaponMoves.Swing s = WeaponMoves.of(this).set().swings()[swing];
        return Math.max(0.8f + 0.13f * speed(), (s.hit + (s.end - s.hit) * 0.42f) / (0.045f * pause()));
    }

    public List<Cost> costs() {
        List<Cost> out = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            next:
            for (Cost c : part(k).costs()) {
                for (int i = 0; i < out.size(); i++) {
                    if (!out.get(i).from().equals(c.from())) continue;
                    out.set(i, new Cost(out.get(i).count() + c.count(), c.from()));
                    continue next;
                }
                out.add(c);
            }
        }
        return out;
    }

    public String nameKey() {
        for (WeaponParts e : EXAMPLES) if (e.handle == handle && e.head == head) return "weapon.nuclearsq.name." + e.head.id;
        return "weapon.nuclearsq.name.own";
    }
}
