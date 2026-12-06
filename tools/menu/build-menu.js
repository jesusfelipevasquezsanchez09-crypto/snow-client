const fs = require('fs'), path = require('path');
const D = require('./data.js');
const src = process.argv[2] || path.join(__dirname, 'mods-source.html');
const mods = D.loadMods(src);
const DATA = { mods, emotes: D.EMOTES, cosmetics: D.COSMETICS, slots: D.SLOTS, petPoses: D.PET_POSES, settings: D.SETTINGS, presets: D.PRESETS };
fs.mkdirSync(path.join(__dirname, 'dist'), { recursive: true });
let html = fs.readFileSync(path.join(__dirname, 'template.html'), 'utf8');
html = html.replace('/*DATA*/', () => JSON.stringify(DATA)).replace('/*LOGO*/', () => fs.readFileSync(path.join(__dirname, 'logo.b64'), 'utf8').trim());
fs.writeFileSync(path.join(__dirname, 'dist', 'snow-client-menu.html'), html);
console.log('HTML OK', mods.length, 'mods');

const J = s => JSON.stringify(String(s));
const optJ = o => o.type === 'key' ? `k(${J(o.label)}, ${o.def})` : o.type === 'range' ? `r(${J(o.label)}, ${o.min}, ${o.max}, ${o.def})` : o.type === 'toggle' ? `t(${J(o.label)}, ${!!o.def})` : `s(${J(o.label)}, ${J(o.def)}, ${o.options.map(J).join(', ')})`;
let java = `package cc.snow.cosmetics.ui;

import java.util.ArrayList;
import java.util.List;

/** GENERADO por tools/menu/build-menu.js desde tools/menu/data.js: no se edita a mano. Los mismos datos alimentan el HTML. */
public final class MenuData {
    public record Opt(String type, String label, int min, int max, String def, String[] options) {
    }

    public record Mod(String id, String name, String cat, String desc, boolean isNew, boolean on, List<Opt> opts) {
    }

    public record Emote(String id, String name, String cat, String desc, boolean isNew) {
    }

    public record Setting(String id, String group, String label, String desc, String type, int min, int max, String def, String[] options, String unit) {
    }

    public static final List<Mod> MODS = new ArrayList<>();
    public static final List<Emote> EMOTES = new ArrayList<>();
    public static final List<Setting> SETTINGS = new ArrayList<>();
    public static final String[] SETTING_GROUPS = {${D.SETTINGS.map(g => J(g.group)).join(', ')}};
    public static final String[] PROFILE_PRESETS = {${Object.keys(D.PRESETS).map(J).join(', ')}};
    public static final String[][] PRESET_MODS = {${Object.values(D.PRESETS).map(v => v ? '{' + v.map(J).join(', ') + '}' : '{}').join(', ')}};

    private MenuData() {
    }

    private static Opt r(String label, int min, int max, int def) {
        return new Opt("range", label, min, max, String.valueOf(def), null);
    }

    private static Opt t(String label, boolean def) {
        return new Opt("toggle", label, 0, 0, String.valueOf(def), null);
    }

    private static Opt s(String label, String def, String... options) {
        return new Opt("select", label, 0, 0, def, options);
    }

    // tecla (código GLFW); se elige pulsándola en el menú
    private static Opt k(String label, int def) {
        return new Opt("key", label, 0, 0, String.valueOf(def), null);
    }

    private static void mod(String id, String name, String cat, String desc, boolean isNew, boolean on, Opt... opts) {
        MODS.add(new Mod(id, name, cat, desc, isNew, on, List.of(opts)));
    }

    private static void emote(String id, String name, String cat, String desc, boolean isNew) {
        EMOTES.add(new Emote(id, name, cat, desc, isNew));
    }

    private static void set(String id, String group, String label, String desc, String type, int min, int max, String def, String unit, String... options) {
        SETTINGS.add(new Setting(id, group, label, desc, type, min, max, def, options, unit));
    }

    static {
`;
for (const m of mods) java += `        mod(${J(m.id)}, ${J(m.name)}, ${J(m.cat)}, ${J(m.desc)}, ${m.isNew}, ${m.on}${m.opts.length ? ',\n            ' + m.opts.map(optJ).join(',\n            ') : ''});\n`;
for (const e of D.EMOTES) java += `        emote(${J(e.id)}, ${J(e.name)}, ${J(e.cat)}, ${J(e.desc)}, ${!!e.isNew});\n`;
for (const g of D.SETTINGS) for (const i of g.items) java += `        set(${J(i.id)}, ${J(g.group)}, ${J(i.label)}, ${J(i.desc)}, ${J(i.type)}, ${i.min || 0}, ${i.max || 0}, ${J(i.def)}, ${J(i.unit || '')}${i.options ? ', ' + i.options.map(J).join(', ') : ''});\n`;
java += `    }\n}\n`;
fs.writeFileSync(path.join(__dirname, 'dist', 'MenuData.java'), java);
const target = path.join(__dirname, '..', '..', 'snow-cosmetics-addon', 'src', 'main', 'java', 'cc', 'snow', 'cosmetics', 'ui');
if (fs.existsSync(target)) fs.copyFileSync(path.join(__dirname, 'dist', 'MenuData.java'), path.join(target, 'MenuData.java'));
fs.copyFileSync(path.join(__dirname, 'dist', 'snow-client-menu.html'), path.join(__dirname, '..', '..', 'snow-client-menu.html'));
console.log('Java OK');
