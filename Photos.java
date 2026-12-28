package nl.nxthxn.phone;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

final class Photos {
    static final int SIZE = 256;
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("pocketphone");
    }

    static void capture(Minecraft mc) {
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), shot -> {
            try (shot; NativeImage out = new NativeImage(SIZE, SIZE, false)) {
                int side = Math.min(shot.getWidth(), shot.getHeight()) * 7 / 10;
                int left = (shot.getWidth() - side) / 2, top = (shot.getHeight() - side) / 2;
                for (int x = 0; x < SIZE; x++) {
                    for (int y = 0; y < SIZE; y++) {
                        out.setPixel(x, y, 0xFF000000 | shot.getPixel(left + x * side / SIZE, top + y * side / SIZE));
                    }
                }
                Files.createDirectories(dir());
                out.writeToFile(dir().resolve("photo_" + System.currentTimeMillis() + ".png"));
            } catch (IOException e) {
                e.printStackTrace();
            }
            mc.gui.setScreen(new PhoneScreen(PhoneScreen.Page.GALLERY));
        });
    }

    /** Newest first. */
    static List<String> list() {
        if (!Files.isDirectory(dir())) return List.of();
        try (Stream<Path> files = Files.list(dir())) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.matches("photo_\\d+\\.png"))
                    .sorted((a, b) -> b.compareTo(a))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    static List<String> posts() {
        try {
            return new ArrayList<>(Files.readAllLines(dir().resolve("posts.txt")));
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    /** A post is stored as "file filterNumber". */
    static void post(String file, int filter) {
        List<String> posts = posts();
        posts.add(0, file + " " + filter);
        try {
            Files.write(dir().resolve("posts.txt"), posts);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    static Identifier texture(String file, int filter) {
        String key = file.replace(".png", "") + "_" + filter;
        Identifier cached = TEXTURES.get(key);
        if (cached != null) return cached;
        try (InputStream in = Files.newInputStream(dir().resolve(file))) {
            NativeImage image = NativeImage.read(in);
            if (filter != 0) apply(image, filter);
            Identifier id = Identifier.fromNamespaceAndPath("pocketphone", key);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> key, image));
            TEXTURES.put(key, id);
            return id;
        } catch (IOException e) {
            return null;
        }
    }

    private static void apply(NativeImage image, int filter) {
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                int c = image.getPixel(x, y);
                int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                if (filter == 1) {
                    r = g = b = (r * 30 + g * 59 + b * 11) / 100;
                } else {
                    r = Math.min(255, r + 30);
                    b = Math.max(0, b - 30);
                }
                image.setPixel(x, y, 0xFF000000 | r << 16 | g << 8 | b);
            }
        }
    }
}
