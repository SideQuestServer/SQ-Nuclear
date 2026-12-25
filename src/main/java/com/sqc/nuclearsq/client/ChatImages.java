package com.sqc.nuclearsq.client;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;

public final class ChatImages {
    private ChatImages() {}

    public record Frame(BufferedImage image, int millis) {}

    private static final int MAX_BYTES = 25 << 20, MAX_SIDE = 320, MAX_FRAMES = 600;
    private static final long MAX_SOURCE = 40_000_000L, MAX_GIF_SOURCE = 4_000_000L, MAX_PIXELS = 8_000_000L;
    private static final Pattern TENOR_IMAGE = Pattern.compile(
            "property=\"og:image\" content=\"https://media\\d*\\.tenor\\.com/(?:m/)?([\\w-]+)AAAA\\w/([\\w.-]+\\.gif)\"");

    public static boolean allowed(URI uri) {
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getPort() != -1 || uri.getUserInfo() != null) return false;
        String path = uri.getPath().toLowerCase(Locale.ROOT);
        return switch (uri.getHost().toLowerCase(Locale.ROOT)) {
            case "cdn.discordapp.com", "media.discordapp.net" -> path.startsWith("/attachments/") && path.matches(".*\\.(gif|png|jpe?g)");
            case "tenor.com", "www.tenor.com" -> path.matches("(/[a-z-]+)?/view/.+");
            case "media.tenor.com", "media1.tenor.com" -> path.endsWith(".gif");
            default -> false;
        };
    }

    public static URI tenorImage(String html) {
        Matcher m = TENOR_IMAGE.matcher(html);
        return m.find() ? URI.create("https://media.tenor.com/" + m.group(1) + "AAAAM/" + m.group(2)) : null;
    }

    public static List<Frame> load(URI uri) throws IOException, InterruptedException {
        try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            byte[] data = get(http, uri);
            if (uri.getPath().contains("/view/")) {
                URI image = tenorImage(new String(data, StandardCharsets.UTF_8));
                if (image == null) throw new IOException("no image on page");
                data = get(http, image);
            }
            return decode(data);
        }
    }

    private static byte[] get(HttpClient http, URI uri) throws IOException, InterruptedException {
        for (int hop = 0; hop < 4 && allowed(uri); hop++) {
            HttpResponse<InputStream> r = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = r.body()) {
                if (r.statusCode() == 200) {
                    byte[] data = in.readNBytes(MAX_BYTES + 1);
                    if (data.length > MAX_BYTES) throw new IOException("too large");
                    return data;
                }
                if (r.statusCode() / 100 != 3) throw new IOException("status " + r.statusCode());
                uri = uri.resolve(r.headers().firstValue("location").orElseThrow(() -> new IOException("no location")));
            }
        }
        throw new IOException("address not allowed");
    }

    public static List<Frame> decode(byte[] data) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException("unknown format");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                return reader.getFormatName().equalsIgnoreCase("gif") ? gif(reader) : List.of(still(reader));
            } finally {
                reader.dispose();
            }
        }
    }

    private static Frame still(ImageReader reader) throws IOException {
        int w = reader.getWidth(0), h = reader.getHeight(0);
        if ((long) w * h > MAX_SOURCE) throw new IOException("too large");
        ImageReadParam param = reader.getDefaultReadParam();
        int step = Math.max(1, Math.max(w, h) / (MAX_SIDE * 2));
        param.setSourceSubsampling(step, step, 0, 0);
        return new Frame(scale(reader.read(0, param), Math.min(1.0, (double) MAX_SIDE / Math.max(w, h)), w, h), 0);
    }

    private static List<Frame> gif(ImageReader reader) throws IOException {
        int count = Math.min(MAX_FRAMES, reader.getNumImages(true)), w = reader.getWidth(0), h = reader.getHeight(0);
        IIOMetadataNode screen = node(reader.getStreamMetadata(), "LogicalScreenDescriptor");
        if (screen != null) {
            w = Math.max(w, number(screen, "logicalScreenWidth"));
            h = Math.max(h, number(screen, "logicalScreenHeight"));
        }
        if ((long) w * h > MAX_GIF_SOURCE) throw new IOException("too large");
        double scale = Math.min(Math.min(1.0, (double) MAX_SIDE / Math.max(w, h)), Math.sqrt((double) MAX_PIXELS / ((double) w * h * count)));
        BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        List<Frame> frames = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            IIOMetadata meta = reader.getImageMetadata(i);
            IIOMetadataNode control = node(meta, "GraphicControlExtension"), place = node(meta, "ImageDescriptor");
            BufferedImage part = reader.read(i);
            Rectangle area = new Rectangle(number(place, "imageLeftPosition"), number(place, "imageTopPosition"), part.getWidth(), part.getHeight());
            String disposal = control == null ? "" : control.getAttribute("disposalMethod");
            BufferedImage before = disposal.equals("restoreToPrevious") ? scale(canvas, 1, w, h) : null;
            g.drawImage(part, area.x, area.y, null);
            int delay = control == null ? 0 : number(control, "delayTime") * 10;
            frames.add(new Frame(scale(canvas, scale, w, h), delay < 20 ? 100 : delay));
            g.setComposite(AlphaComposite.Src);
            if (before != null) g.drawImage(before, 0, 0, null);
            else if (disposal.equals("restoreToBackgroundColor")) {
                g.setComposite(AlphaComposite.Clear);
                g.fill(area);
            }
            g.setComposite(AlphaComposite.SrcOver);
        }
        g.dispose();
        return frames;
    }

    private static BufferedImage scale(BufferedImage src, double scale, int w, int h) {
        BufferedImage out = new BufferedImage(Math.max(1, (int) (w * scale)), Math.max(1, (int) (h * scale)), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, out.getWidth(), out.getHeight(), null);
        g.dispose();
        return out;
    }

    private static IIOMetadataNode node(IIOMetadata meta, String name) {
        if (meta == null) return null;
        var found = ((IIOMetadataNode) meta.getAsTree(meta.getNativeMetadataFormatName())).getElementsByTagName(name);
        return found.getLength() == 0 ? null : (IIOMetadataNode) found.item(0);
    }

    private static int number(IIOMetadataNode node, String name) {
        return Integer.parseInt(node.getAttribute(name));
    }
}
