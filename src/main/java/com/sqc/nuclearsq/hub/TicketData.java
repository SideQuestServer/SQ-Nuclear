package com.sqc.nuclearsq.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class TicketData extends SavedData {
    private static final String KEY = "nuclearsq_tickets";
    private static final SavedData.Factory<TicketData> FACTORY = new SavedData.Factory<>(TicketData::new, TicketData::load, null);

    public static final int MAX_TEXT = 500, MAX_SUBJECT = 40, MAX_OPEN = 3, MAX_MSGS = 300, MAX_CLOSED = 300, MAX_NOTES = 200, MAX_MARKED = 20;
    public static final List<String> CATEGORIES = List.of("help", "bug", "player", "claim", "loss", "other");

    public record Msg(int id, UUID from, String name, boolean staff, boolean link, String text, long time) {}

    public static final class Ticket {
        public final int id;
        public final UUID player;
        public String name;
        public final String category, subject;
        @Nullable public final GlobalPos pos;
        public boolean done;
        @Nullable public UUID staff;
        public int readStaff, readPlayer;
        public long changed;
        public final List<Msg> msgs = new ArrayList<>();

        Ticket(int id, UUID player, String name, String category, String subject, @Nullable GlobalPos pos) {
            this.id = id;
            this.player = player;
            this.name = name;
            this.category = category;
            this.subject = subject;
            this.pos = pos;
        }

        public int unread(boolean forStaff) {
            int n = 0, read = forStaff ? readStaff : readPlayer;
            for (Msg m : msgs) if (m.staff() != forStaff && m.id() > read) n++;
            return n;
        }

        public Msg last() {
            return msgs.get(msgs.size() - 1);
        }
    }

    public record Note(int id, int ticket, int msg, String title, String text) {}

    private final TreeMap<Integer, Ticket> tickets = new TreeMap<>();
    private final List<Note> notes = new ArrayList<>();
    private int nextTicket = 1, nextMsg = 1, nextNote = 1;

    public static TicketData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    public static String clean(String s, int max) {
        s = s.replaceAll("[\\p{Cntrl}\\p{Cf}\\u2028\\u2029§&&[^\\n]]", " ").strip();
        return s.length() > max ? s.substring(0, max) : s;
    }

    @Nullable
    public Ticket ticket(int id) {
        return tickets.get(id);
    }

    public List<Ticket> list(@Nullable UUID player) {
        List<Ticket> out = new ArrayList<>();
        for (Ticket t : tickets.values()) if (player == null || t.player.equals(player)) out.add(t);
        out.sort((a, b) -> a.done != b.done ? a.done ? 1 : -1 : Long.compare(b.changed, a.changed));
        return out;
    }

    public List<Note> notes() {
        return notes;
    }

    public int unread(@Nullable UUID player) {
        int n = 0;
        for (Ticket t : tickets.values()) if (player == null || t.player.equals(player)) n += t.unread(player == null);
        return n;
    }

    @Nullable
    public Ticket create(UUID player, String name, String category, String subject, String text, @Nullable GlobalPos pos, long now) {
        subject = clean(subject, MAX_SUBJECT).replace('\n', ' ');
        text = clean(text, MAX_TEXT);
        if (subject.isEmpty() || text.isEmpty() || !CATEGORIES.contains(category)) return null;
        if (tickets.values().stream().filter(t -> !t.done && t.player.equals(player)).count() >= MAX_OPEN) return null;
        Ticket t = new Ticket(nextTicket++, player, name, category, subject, pos);
        tickets.put(t.id, t);
        say(t, player, name, false, false, text, now);
        return t;
    }

    @Nullable
    public Msg say(Ticket t, UUID from, String name, boolean staff, boolean link, String text, long now) {
        text = clean(text, MAX_TEXT);
        if (text.isEmpty() && !link) return null;
        Msg m = new Msg(nextMsg++, from, name, staff, link, text, now);
        t.msgs.add(m);
        if (t.msgs.size() > MAX_MSGS) t.msgs.remove(1);
        t.changed = now;
        t.done = false;
        if (staff) {
            if (t.staff == null) t.staff = from;
            t.readStaff = m.id();
        } else {
            t.name = name;
            t.readPlayer = m.id();
        }
        setDirty();
        return m;
    }

    public void read(Ticket t, boolean staff) {
        if (t.unread(staff) == 0) return;
        if (staff) t.readStaff = t.last().id();
        else t.readPlayer = t.last().id();
        setDirty();
    }

    public void done(Ticket t, boolean done, long now) {
        t.done = done;
        t.changed = now;
        if (done) t.readStaff = t.last().id();
        setDirty();
        List<Ticket> closed = new ArrayList<>(tickets.values().stream().filter(x -> x.done).toList());
        closed.sort((a, b) -> Long.compare(a.changed, b.changed));
        for (int i = 0; i < closed.size() - MAX_CLOSED; i++) tickets.remove(closed.get(i).id);
    }

    public boolean note(Ticket t, List<Integer> marked) {
        List<Msg> found = t.msgs.stream().filter(m -> marked.contains(m.id())).limit(MAX_MARKED).toList();
        if (found.isEmpty() || notes.size() >= MAX_NOTES) return false;
        StringBuilder sb = new StringBuilder();
        for (Msg m : found) sb.append(sb.isEmpty() ? "" : "\n").append(m.link() ? "Issue-Tracker" : m.text());
        notes.add(0, new Note(nextNote++, t.id, found.get(0).id(), t.subject, sb.toString()));
        setDirty();
        return true;
    }

    public boolean note(String text) {
        text = clean(text, MAX_TEXT);
        if (text.isEmpty() || notes.size() >= MAX_NOTES) return false;
        String first = text.split("\n")[0];
        notes.add(0, new Note(nextNote++, 0, 0, first.length() > MAX_SUBJECT ? first.substring(0, MAX_SUBJECT) : first, text));
        setDirty();
        return true;
    }

    public void deleteNote(int id) {
        if (notes.removeIf(n -> n.id() == id)) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putIntArray("next", new int[] {nextTicket, nextMsg, nextNote});
        ListTag list = new ListTag();
        for (Ticket t : tickets.values()) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", t.id);
            c.putUUID("player", t.player);
            c.putString("name", t.name);
            c.putString("cat", t.category);
            c.putString("subject", t.subject);
            if (t.pos != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, t.pos).result().ifPresent(p -> c.put("pos", p));
            c.putBoolean("done", t.done);
            if (t.staff != null) c.putUUID("staff", t.staff);
            c.putIntArray("read", new int[] {t.readStaff, t.readPlayer});
            c.putLong("changed", t.changed);
            ListTag ms = new ListTag();
            for (Msg m : t.msgs) ms.add(write(m));
            c.put("msgs", ms);
            list.add(c);
        }
        tag.put("tickets", list);
        ListTag ns = new ListTag();
        for (Note n : notes) ns.add(write(n));
        tag.put("notes", ns);
        return tag;
    }

    static CompoundTag write(Msg m) {
        CompoundTag e = new CompoundTag();
        e.putInt("id", m.id());
        e.putUUID("from", m.from());
        e.putString("name", m.name());
        e.putBoolean("staff", m.staff());
        e.putBoolean("link", m.link());
        e.putString("text", m.text());
        e.putLong("time", m.time());
        return e;
    }

    static CompoundTag write(Note n) {
        CompoundTag e = new CompoundTag();
        e.putInt("id", n.id());
        e.putInt("ticket", n.ticket());
        e.putInt("msg", n.msg());
        e.putString("title", n.title());
        e.putString("text", n.text());
        return e;
    }

    public static TicketData load(CompoundTag tag, HolderLookup.Provider registries) {
        TicketData d = new TicketData();
        int[] next = tag.getIntArray("next");
        if (next.length == 3) {
            d.nextTicket = next[0];
            d.nextMsg = next[1];
            d.nextNote = next[2];
        }
        for (Tag e : tag.getList("tickets", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            Ticket t = new Ticket(c.getInt("id"), c.getUUID("player"), c.getString("name"), c.getString("cat"), c.getString("subject"),
                    c.contains("pos") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, c.get("pos")).result().orElse(null) : null);
            t.done = c.getBoolean("done");
            t.staff = c.hasUUID("staff") ? c.getUUID("staff") : null;
            int[] read = c.getIntArray("read");
            if (read.length == 2) {
                t.readStaff = read[0];
                t.readPlayer = read[1];
            }
            t.changed = c.getLong("changed");
            for (Tag m : c.getList("msgs", Tag.TAG_COMPOUND)) {
                CompoundTag k = (CompoundTag) m;
                t.msgs.add(new Msg(k.getInt("id"), k.getUUID("from"), k.getString("name"), k.getBoolean("staff"), k.getBoolean("link"), k.getString("text"), k.getLong("time")));
            }
            if (!t.msgs.isEmpty()) d.tickets.put(t.id, t);
        }
        for (Tag e : tag.getList("notes", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) e;
            d.notes.add(new Note(n.getInt("id"), n.getInt("ticket"), n.getInt("msg"), n.getString("title"), n.getString("text")));
        }
        return d;
    }
}
