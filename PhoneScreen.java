package nl.nxthxn.phone;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public class PhoneScreen extends Screen {
    enum Page { HOME, CONTACTS, CALL, CAMERA, GALLERY, PHOTO, FEED }

    private record Spot(int x, int y, int w, int h, Runnable action) {}

    private static final String[] FILTERS = {"Normal", "B&W", "Warm"};
    private static final int W = 130, H = 224, WHITE = 0xFFFFFFFF, GREY = 0xFFAAAAAA;

    private final List<Spot> spots = new ArrayList<>();
    private Page page;
    private String photo;
    private int filter, scroll, left, top;

    PhoneScreen() {
        this(PhoneClient.callId == null ? Page.HOME : Page.CALL);
    }

    PhoneScreen(Page page) {
        super(Component.literal("PocketPhone"));
        this.page = page;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Keeps the world sharp behind the phone instead of blurring it. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
    }

    private void go(Page next) {
        page = next;
        scroll = 0;
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, String label, Runnable action) {
        g.fill(x, y, x + w, y + h, color);
        g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, WHITE);
        spots.add(new Spot(x, y, w, h, action));
    }

    private void image(GuiGraphicsExtractor g, String file, int look, int x, int y, int size) {
        Identifier id = Photos.texture(file, look);
        if (id != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, size, size,
                    Photos.SIZE, Photos.SIZE, Photos.SIZE, Photos.SIZE);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        spots.clear();
        left = (width - W) / 2;
        top = (height - H) / 2;
        g.fill(left - 3, top - 3, left + W + 3, top + H + 3, 0xFF5A1010);
        g.fill(left, top, left + W, top + H, 0xFF1C1F2B);
        g.text(font, PhoneClient.clock(), left + 6, top + 5, WHITE);

        switch (page) {
            case HOME -> home(g);
            case CONTACTS -> contacts(g);
            case CALL -> call(g);
            case CAMERA -> camera(g);
            case GALLERY -> gallery(g);
            case PHOTO -> photo(g);
            case FEED -> feed(g);
        }
        if (page != Page.HOME) {
            button(g, left + 40, top + H - 16, 50, 12, 0xFF444857, "Home", () -> go(Page.HOME));
        }
    }

    private void home(GuiGraphicsExtractor g) {
        g.fill(left + 8, top + 20, left + W - 8, top + 66, 0xFF2C3147);
        g.centeredText(font, PhoneClient.clock(), left + W / 2, top + 30, WHITE);
        String weather = minecraft.level.isThundering() ? "Thunder" : minecraft.level.isRaining() ? "Rain" : "Clear";
        g.centeredText(font, weather, left + W / 2, top + 46, GREY);

        button(g, left + 10, top + 80, 50, 40, 0xFF22A55B, "Call", () -> go(Page.CONTACTS));
        button(g, left + 70, top + 80, 50, 40, 0xFF555555, "Camera", () -> go(Page.CAMERA));
        button(g, left + 10, top + 130, 50, 40, 0xFFD9822B, "Photos", () -> go(Page.GALLERY));
        button(g, left + 70, top + 130, 50, 40, 0xFF8E44AD, "Feed", () -> go(Page.FEED));
    }

    private void contacts(GuiGraphicsExtractor g) {
        g.text(font, "Video call", left + 8, top + 20, WHITE);
        List<PlayerInfo> players = minecraft.getConnection().getListedOnlinePlayers().stream()
                .filter(p -> !p.getProfile().id().equals(minecraft.player.getUUID()))
                .toList();
        if (players.isEmpty()) g.text(font, "Nobody online", left + 8, top + 38, GREY);
        scroll = Math.max(0, Math.min(scroll, players.size() - 9));
        for (int i = scroll; i < Math.min(players.size(), scroll + 9); i++) {
            var profile = players.get(i).getProfile();
            int y = top + 34 + (i - scroll) * 19;
            button(g, left + 6, y, W - 12, 17, 0xFF2C3147, profile.name(), () -> {
                PhoneClient.callId = profile.id();
                PhoneClient.callName = profile.name();
                PhoneClient.callStart = System.currentTimeMillis();
                go(Page.CALL);
            });
        }
    }

    private void call(GuiGraphicsExtractor g) {
        if (PhoneClient.callId == null) {
            go(Page.CONTACTS);
            return;
        }
        PhoneClient.drawCall(g, left + 8, top + 22, left + W - 8, top + 180, 55);
        button(g, left + 35, top + 186, 60, 18, 0xFFD63031, "End call", () -> {
            PhoneClient.callId = null;
            go(Page.CONTACTS);
        });
    }

    private void camera(GuiGraphicsExtractor g) {
        g.centeredText(font, "Aim first, then", left + W / 2, top + 70, GREY);
        g.centeredText(font, "take the photo", left + W / 2, top + 82, GREY);
        button(g, left + 35, top + 160, 60, 28, 0xFFDDDDDD, "SNAP", () -> {
            PhoneClient.shutter = 3;
            minecraft.gui.setScreen(null);
        });
    }

    private void gallery(GuiGraphicsExtractor g) {
        List<String> files = Photos.list();
        if (files.isEmpty()) g.centeredText(font, "No photos yet", left + W / 2, top + 90, GREY);
        scroll = Math.max(0, Math.min(scroll, (files.size() - 1) / 3 - 3));
        for (int i = scroll * 3; i < Math.min(files.size(), scroll * 3 + 12); i++) {
            String file = files.get(i);
            int n = i - scroll * 3;
            int x = left + 5 + n % 3 * 41, y = top + 22 + n / 3 * 41;
            image(g, file, 0, x, y, 38);
            spots.add(new Spot(x, y, 38, 38, () -> {
                photo = file;
                filter = 0;
                go(Page.PHOTO);
            }));
        }
    }

    private void photo(GuiGraphicsExtractor g) {
        image(g, photo, filter, left + 5, top + 24, 120);
        button(g, left + 15, top + 154, 100, 18, 0xFF444857, "Filter: " + FILTERS[filter],
                () -> filter = (filter + 1) % FILTERS.length);
        button(g, left + 35, top + 180, 60, 18, 0xFF0A84FF, "Post", () -> {
            Photos.post(photo, filter);
            go(Page.FEED);
        });
    }

    private void feed(GuiGraphicsExtractor g) {
        List<String> posts = Photos.posts();
        g.text(font, minecraft.player.getName().getString(), left + 8, top + 18, WHITE);
        g.text(font, posts.size() + " posts", left + 8, top + 30, GREY);
        if (posts.isEmpty()) return;
        scroll = Math.max(0, Math.min(scroll, posts.size() - 1));
        String[] parts = posts.get(scroll).split(" ");
        image(g, parts[0], Integer.parseInt(parts[1]), left + 5, top + 48, 120);
        g.centeredText(font, "Scroll for more", left + W / 2, top + 180, GREY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Spot s : List.copyOf(spots)) {
            if (event.x() >= s.x && event.x() < s.x + s.w && event.y() >= s.y && event.y() < s.y + s.h) {
                s.action.run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        return true;
    }
}
