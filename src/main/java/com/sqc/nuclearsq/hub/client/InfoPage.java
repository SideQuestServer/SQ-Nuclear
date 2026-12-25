package com.sqc.nuclearsq.hub.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.progression.client.ProgressionScreen;

import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;

final class InfoPage {
    private static final String NEWS = "news", NEXT = "next", INFO = "info", CURSEFORGE = "https://www.curseforge.com/minecraft/mc-mods/sq-nuclear/files", DISCORD = "https://discord.gg/9DUcANyAvV";
    private static final int H = 201, LIST = 92, LINE = 11;

    private record Line(FormattedCharSequence text, int indent, int level) {}

    private final Ui.Scroll keys = new Ui.Scroll(), page = new Ui.Scroll();
    private final List<Line> lines = new ArrayList<>();
    private List<String> pages;
    private String open = NEWS, shown = "", news;

    private static String version(String mod) {
        return ModList.get().getModContainerById(mod).map(c -> c.getModInfo().getVersion().toString()).orElse("");
    }

    private static String config(ModContainer mod, String key) {
        return mod.getModInfo().getConfig().<Object>getConfigElement(key).map(Object::toString).orElse("");
    }

    private void info(Ui ui, int x, int y, int w) {
        var p = ui.p;
        var mc = Minecraft.getInstance();
        ModContainer mod = ModList.get().getModContainerById(NuclearSQ.MODID).orElseThrow();
        int half = (w - 28) / 2, rx = x + 20 + half;
        ui.box(x, y + 57, w, 73, p.edge(), p.card());
        ui.text(mod.getModInfo().getDisplayName(), x + 8, y + 63, p.gold());
        ui.field(x + 8, y + 76, half, Ui.t("info.version"), version(NuclearSQ.MODID), p.white());
        ui.field(rx, y + 76, half, "Minecraft", SharedConstants.getCurrentVersion().getName(), p.text());
        ui.field(x + 8, y + 89, half, "NeoForge", version("neoforge"), p.text());
        ui.field(rx, y + 89, half, Ui.t("info.author"), config(mod, "authors"), p.text());
        ui.wrap(config(mod, "credits"), x + 8, y + 104, w - 16, 2, p.soft());
        int bw = (w - 8) / 3;
        String web = HubClient.hub.getString("web"), issue = HubClient.hub.getString("issue");
        ui.button(x, y + 134, bw, 17, Ui.t("link.web"), p.blue(), false, !web.isEmpty(), () -> HubClient.link(web));
        ui.button(x + bw + 4, y + 134, bw, 17, Ui.t("info.issue"), p.blue(), false, !issue.isEmpty(), () -> HubClient.link(issue));
        ui.button(x + w - bw, y + 134, bw, 17, Ui.t("link.compendium"), p.gold(), () -> mc.setScreen(new ProgressionScreen()));

        List<KeyMapping> all = Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().contains(NuclearSQ.MODID)).sorted(Comparator.comparing(k -> Component.translatable(k.getName()).getString())).toList();
        ui.text(Ui.t("info.keys"), x, y + 157, p.gold());
        int top = y + 169, h = H - 112, total = (all.size() + 1) * 16, kw = total > h ? w - 10 : w;
        keys.area(x, top, w, h, total);
        ui.g.enableScissor(x, top, x + w, top + h);
        for (int i = 0; i <= all.size(); i++) {
            int yy = top + i * 16 - keys.at;
            Component key = (i == 0 ? mc.options.keyPlayerList : all.get(i - 1)).getTranslatedKeyMessage();
            ui.fill(x, yy, x + kw, yy + 14, p.card());
            ui.right(key, x + kw - 5, yy + 3, p.gold());
            ui.fit(i == 0 ? Ui.t("title") : Component.translatable(all.get(i - 1).getName()), x + 5, yy + 3, kw - 18 - ui.width(key), p.text());
        }
        ui.g.disableScissor();
        ui.scroll(keys, x, top, w, h, total);
    }

    void draw(Ui ui, int x, int y, int w) {
        if (pages == null) pages();
        for (int i = 0; i < pages.size(); i++) {
            String v = pages.get(i);
            ui.button(x + 10, y + 57 + i * 20, LIST, 17, label(v), ui.p.gold(), v.equals(open), true, () -> open = v);
        }
        ui.button(x + 10, y + 21 + H, LIST, 17, "CurseForge", ui.p.blue(), () -> HubClient.link(CURSEFORGE));
        ui.button(x + 10, y + 41 + H, LIST, 17, Ui.t("link.discord"), ui.p.blue(), () -> HubClient.link(DISCORD));
        int bx = x + 18 + LIST, bw = w - 28 - LIST;
        if (open.equals(INFO)) {
            info(ui, bx, y, bw);
            return;
        }
        if (open.equals(NEWS) && unread()) NuclearClientConfig.setNewsRead(news);
        ui.box(bx, y + 57, bw, H, ui.p.edge(), ui.p.card());
        read(ui, open.equals(NEWS) ? "news/" : "changelog/" + open + "/", bx, y, bw);
    }

    boolean unread() {
        if (news == null) {
            try (BufferedReader in = Minecraft.getInstance().getResourceManager().openAsReader(file("news/en_us"))) {
                news = Integer.toHexString(in.lines().toList().hashCode());
            } catch (IOException e) {
                news = "";
            }
        }
        return !news.isEmpty() && !news.equals(NuclearClientConfig.newsRead());
    }

    private void read(Ui ui, String dir, int bx, int y, int bw) {
        int top = y + 62, h = H - 10;
        load(ui, dir, bw - 28);
        int total = lines.size() * LINE;
        page.area(bx + 8, top, bw - 12, h, total);
        ui.g.enableScissor(bx, top, bx + bw, top + h);
        for (int i = page.at / LINE; i < lines.size() && i * LINE - page.at < h; i++) {
            Line l = lines.get(i);
            int yy = top + i * LINE - page.at + 1;
            if (l.indent < 0) ui.fill(bx - l.indent, yy + 3, bx - l.indent + 2, yy + 5, ui.p.gold());
            ui.g.drawString(ui.font, l.text, bx + (l.level < 2 ? 8 : Math.abs(l.indent) + 7), yy, l.level == 0 ? ui.p.gold() : l.level == 1 ? ui.p.white() : ui.p.text(), false);
        }
        ui.g.disableScissor();
        ui.scroll(page, bx + 8, top, bw - 12, h, total);
    }

    private void pages() {
        pages = new ArrayList<>(Minecraft.getInstance().getResourceManager().listResources("changelog", f -> f.getNamespace().equals(NuclearSQ.MODID) && f.getPath().endsWith("/en_us.txt")).keySet().stream().map(f -> f.getPath().split("/")[1]).filter(v -> !v.equals(NEXT)).sorted(Comparator.comparing(DefaultArtifactVersion::new).reversed()).toList());
        pages.addAll(0, List.of(NEWS, NEXT));
        pages.add(INFO);
    }

    private Object label(String v) {
        if (v.equals(NEWS)) return Ui.t("news.letter");
        if (v.equals(INFO)) return Ui.t("info.mod");
        String mod = version(NuclearSQ.MODID);
        return !v.equals(NEXT) ? v : pages.size() > 3 && new DefaultArtifactVersion(mod).compareTo(new DefaultArtifactVersion(pages.get(2))) > 0 ? mod : Ui.t("changes.next");
    }

    private void load(Ui ui, String dir, int w) {
        var mc = Minecraft.getInstance();
        String key = dir + mc.getLanguageManager().getSelected();
        if (key.equals(shown)) return;
        shown = key;
        page.at = 0;
        lines.clear();
        var files = mc.getResourceManager();
        var file = files.getResource(file(key)).or(() -> files.getResource(file(dir + "en_us")));
        if (file.isEmpty()) return;
        try (BufferedReader in = file.get().openAsReader()) {
            boolean body = false;
            for (String s; (s = in.readLine()) != null;) {
                String t = s.strip().replace("**", "");
                body |= t.startsWith("## ");
                if (!body || t.isEmpty()) continue;
                int level = t.startsWith("## ") ? 0 : t.startsWith("- ") ? 2 : 1, indent = s.startsWith(" ") ? 18 : 8;
                if (level < 2 && !lines.isEmpty()) lines.add(new Line(FormattedCharSequence.EMPTY, 8, 1));
                boolean first = level == 2;
                for (var part : ui.font.split(Component.literal(t.replaceFirst("^(#+|-) ", "")), w - indent + 8)) {
                    lines.add(new Line(part, first ? -indent : indent, level));
                    first = false;
                }
            }
        } catch (IOException e) {
            NuclearSQ.LOGGER.warn("Text {}", key, e);
        }
    }

    private static ResourceLocation file(String name) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, name + ".txt");
    }
}
