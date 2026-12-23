package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.hud.Icon;
import gtnhqol.ingameinfo.hud.Line;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.server.packs.repository.Pack;

/** Memory, frame rate, server and ping (InGame Info XML, tag/TagMisc.java). */
final class MiscTags {

    private MiscTags() {
    }

    static void register() {
        add("memmax", () -> String.valueOf(Runtime.getRuntime().maxMemory()));
        add("memtotal", () -> String.valueOf(Runtime.getRuntime().totalMemory()));
        add("memfree", () -> String.valueOf(Runtime.getRuntime().freeMemory()));
        add("memused", () -> String.valueOf(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()));
        add("fps", () -> String.valueOf(Tag.mc.getFps()));
        add("resourcepack", MiscTags::resourcePack);
        add("entitiesrendered", () -> String.valueOf(Compat.entityCounts(Tag.mc)[0]));
        add("entitiestotal", () -> String.valueOf(Compat.entityCounts(Tag.mc)[1]));
        add("loadedchunks", () -> String.valueOf(Tag.level.getChunkSource().getLoadedChunksCount()));
        add("server", MiscTags::server);
        add("servername", MiscTags::serverName);
        add("serverip", MiscTags::serverIp);
        add("serverport", MiscTags::serverPort);
        add("ping", () -> {
            PlayerInfo info = info();
            return info == null ? "-1" : String.valueOf(info.getLatency());
        });
        Tag.picture("misc", "pingicon", MiscTags::pingIcon);
    }

    private static void add(String name, java.util.function.Supplier<String> value) {
        Tag.add("misc", name, value);
    }

    /**
     * The first chosen pack from the resourcepacks folder, by its file name, as 1.7.10 named it. The game's own packs and
     * the ones mods add do not count: 1.7.10 had neither.
     */
    private static String resourcePack() {
        for (Pack pack : Tag.mc.getResourcePackRepository().getSelectedPacks()) {
            String id = pack.getId();
            if (id.startsWith("file/")) return id.substring("file/".length());
        }
        return "Default";
    }

    /** "name/ip:port" for a remote server, "local:..." for the integrated one. */
    private static String address() {
        return String.valueOf(Tag.player.connection.getConnection().getRemoteAddress());
    }

    private static String server() {
        String address = address();
        int slash = address.indexOf('/');
        if (slash < 0) return "localhost";
        String port = address.substring(address.lastIndexOf(':') + 1);
        return serverName() + (port.equals("25565") ? "" : ":" + port);
    }

    private static String serverName() {
        String address = address();
        int slash = address.indexOf('/');
        if (slash < 0) return "localhost";
        return slash == 0 ? serverIp() : address.substring(0, slash);
    }

    private static String serverIp() {
        String address = address();
        int slash = address.indexOf('/');
        if (slash < 0) return "127.0.0.1";
        return address.substring(slash + 1, address.lastIndexOf(':'));
    }

    private static String serverPort() {
        String address = address();
        if (address.indexOf('/') < 0) return "-1";
        return address.substring(address.lastIndexOf(':') + 1);
    }

    private static PlayerInfo info() {
        return Tag.player.connection.getPlayerInfo(Tag.player.getUUID());
    }

    /** The player list's ping bars, 10x8. */
    private static String pingIcon(Line line) {
        PlayerInfo info = info();
        if (info == null) return "-1";
        int ping = info.getLatency();
        int index = ping < 0 ? 5 : ping < 150 ? 0 : ping < 300 ? 1 : ping < 600 ? 2 : ping < 1000 ? 3 : 4;
        Icon icon = line.icon("pingicon");
        if (!(icon instanceof Icon.Texture)) {
            icon = new Icon.Texture();
            ((Icon.Texture) icon).display(0, 0, 10, 8);
            line.attach("pingicon", icon);
        }
        Icon.Texture texture = (Icon.Texture) icon;
        //#if <=1.20.1
        texture.setTexture("textures/gui/icons.png");
        texture.region(0, 176 + index * 8, 10, 8, 256, 256);
        //#else
        texture.setTexture("textures/gui/sprites/icon/ping_" + (index == 5 ? "unknown" : String.valueOf(5 - index))
                + ".png");
        texture.region(0, 0, 10, 8, 10, 8);
        //#endif
        return line.place("pingicon", icon);
    }
}
