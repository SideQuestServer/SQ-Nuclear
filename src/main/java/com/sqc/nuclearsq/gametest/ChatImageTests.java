package com.sqc.nuclearsq.gametest;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.util.Base64;

import javax.imageio.ImageIO;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.client.ChatImages;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ChatImageTests {
    private ChatImageTests() {}

    private static final String GIF = "R0lGODlhCAAIAJEAAP8AAAAA/wD/AAAAACH5BAUUAAMALAAAAAAIAAgAAAIxBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBEEQBQAh+QQJCgADACwDAAMAAwADAAACCAzDMAzDMEwBACH5BAUKAAMALAAAAAABAAEAAAICVAEAOw==";

    @GameTest(template = "floor", batch = "chat_images")
    public static void chatImagesOnlyFromKnownHosts(GameTestHelper h) {
        for (String ok : new String[] {"https://cdn.discordapp.com/attachments/1/2/a.gif?ex=1&is=2&hm=3", "https://media.discordapp.net/attachments/1/2/A.PNG",
                "https://tenor.com/view/cat-gif-1", "https://tenor.com/de/view/cat-gif-1", "https://media1.tenor.com/m/x/cat.gif"})
            h.assertTrue(ChatImages.allowed(URI.create(ok)), ok + " refused");
        for (String bad : new String[] {"http://cdn.discordapp.com/attachments/1/2/a.gif", "https://example.com/a.gif", "https://cdn.discordapp.com.example.com/attachments/1/2/a.gif",
                "https://cdn.discordapp.com" + (char) 64 + "example.com/attachments/1/2/a.gif", "https://cdn.discordapp.com:8443/attachments/1/2/a.gif",
                "https://cdn.discordapp.com/attachments/1/2/a.zip", "https://tenor.com/search/cat", "https://klipy.com/gifs/cat-kiss-93"})
            h.assertFalse(ChatImages.allowed(URI.create(bad)), bad + " allowed");
        h.assertTrue(URI.create("https://media.tenor.com/JfrX5uK-_qIAAAAM/banana-cat.gif").equals(ChatImages.tenorImage(
                "<meta property=\"og:image\" content=\"https://media1.tenor.com/m/JfrX5uK-_qIAAAAC/banana-cat.gif\">")), "wrong tenor image");
        h.assertTrue(ChatImages.tenorImage("<meta property=\"og:image\" content=\"https://example.com/m/xAAAAC/a.gif\">") == null, "foreign image accepted");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "chat_images")
    public static void chatImagesDecode(GameTestHelper h) throws Exception {
        var gif = ChatImages.decode(Base64.getDecoder().decode(GIF));
        h.assertValueEqual(gif.size(), 3, "frames");
        h.assertValueEqual(gif.get(0).millis(), 200, "first frame time");
        h.assertValueEqual(gif.get(1).image().getRGB(0, 0), 0xFFFF0000, "corner kept from first frame");
        h.assertValueEqual(gif.get(1).image().getRGB(4, 4), 0xFF0000FF, "second frame drawn");
        h.assertValueEqual(gif.get(2).image().getRGB(4, 4) >>> 24, 0, "second frame cleared");
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1000, 500, BufferedImage.TYPE_INT_RGB), "png", out);
        var png = ChatImages.decode(out.toByteArray()).getFirst().image();
        h.assertValueEqual(png.getWidth(), 320, "picture width");
        h.assertValueEqual(png.getHeight(), 160, "picture height");
        h.succeed();
    }
}
