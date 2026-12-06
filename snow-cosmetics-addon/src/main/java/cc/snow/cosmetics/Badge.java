package cc.snow.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class Badge {
    private static final Identifier FONT = Identifier.of("snow_cosmetics", "logo");

    private Badge() {
    }

    private static final java.util.Map<String, Text> ICONS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Text SPACE = Text.literal(" ");

    private static Text prefix(Text original, String glyph) {
        Text icon = ICONS.computeIfAbsent(glyph, g -> Text.literal(g).setStyle(Style.EMPTY.withFont(FONT)));
        return Text.empty().append(icon).append(SPACE).append(original);
    }

    public static Text badged(String name, Text original) {
        if (!cc.snow.cosmetics.ui.ClientConfig.bool("badge")) return null;
        String rank = Ranks.of(name);
        if (rank != null) return prefix(original, Ranks.glyph(rank));
        if (Remote.usesClient(name)) return prefix(original, "\ue000");
        return null;
    }

    public static String nameOf(PlayerListEntry entry) {
        return entry.getProfile().getName();
    }

    public static List<String> tabNames(MinecraftClient client) {
        List<String> out = new ArrayList<>();
        ClientPlayNetworkHandler h = client.getNetworkHandler();
        if (h == null) return out;
        for (PlayerListEntry e : h.getPlayerList()) {
            String n = nameOf(e);
            if (n != null) out.add(n.toLowerCase(java.util.Locale.ROOT));
        }
        return out;
    }
}
