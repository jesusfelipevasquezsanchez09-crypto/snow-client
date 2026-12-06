package cc.snow.cosmetics.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

final class ProfileCode {
    private ProfileCode() {
    }

    private static final String PREFIX = "SNOW1-";

    static String encode(Map<String, ClientConfig.ModState> profile) {
        JsonObject root = new JsonObject();
        for (Map.Entry<String, ClientConfig.ModState> e : profile.entrySet()) {
            JsonObject m = new JsonObject();
            m.addProperty("on", e.getValue().on);
            if (!e.getValue().o.isEmpty()) {
                JsonObject o = new JsonObject();
                for (Map.Entry<String, String> oe : e.getValue().o.entrySet()) o.addProperty(oe.getKey(), oe.getValue());
                m.add("o", o);
            }
            root.add(e.getKey(), m);
        }
        byte[] raw = root.toString().getBytes(StandardCharsets.UTF_8);
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION);
        d.setInput(raw);
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        while (!d.finished()) out.write(buf, 0, d.deflate(buf));
        d.end();
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    static Map<String, ClientConfig.ModState> decode(String code) {
        try {
            code = code == null ? "" : code.trim();
            if (!code.startsWith(PREFIX)) return null;
            byte[] zip = Base64.getUrlDecoder().decode(code.substring(PREFIX.length()));
            Inflater inf = new Inflater();
            inf.setInput(zip);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
                out.write(buf, 0, n);
                if (out.size() > 1 << 20) return null;
            }
            inf.end();
            JsonObject root = JsonParser.parseString(out.toString(StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, ClientConfig.ModState> res = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (ClientConfig.modDef(e.getKey()) == null || !e.getValue().isJsonObject()) continue;
                JsonObject m = e.getValue().getAsJsonObject();
                ClientConfig.ModState s = new ClientConfig.ModState(m.has("on") && m.get("on").getAsBoolean());
                if (m.has("o") && m.get("o").isJsonObject())
                    for (Map.Entry<String, JsonElement> oe : m.getAsJsonObject("o").entrySet())
                        if (oe.getValue().isJsonPrimitive()) s.o.put(oe.getKey(), oe.getValue().getAsString());
                res.put(e.getKey(), s);
            }
            return res.isEmpty() ? null : res;
        } catch (Exception e) {
            return null;
        }
    }
}
