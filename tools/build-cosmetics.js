const fs = require('fs'), path = require('path'), cp = require('child_process');
const ROOT = path.join(__dirname, '..'), ADDON = path.join(ROOT, 'snow-cosmetics-addon'), OUT = path.join(ROOT, 'assets', 'snowcosmetics');

const GROUPS = {
  '1.19': { mcs: ['1.19', '1.19.1', '1.19.2'], target: '1.19.2', loom: '1.14-SNAPSHOT', range: '>=1.19 <=1.19.2', java: 17, overlay: ['old-cape', '1.19.3', 'v-1.19.3', '1.19', 'v-1.19'], exclude: ['mixin/TabMixin.java', 'mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/ShulkerTip.java', 'mixin/ItemStackMixin.java', 'mixin/ScoreboardNumbersMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java', 'mixin/InGameHudMixin.java', 'mixin/BossBarHudMixin.java', 'mixin/AbstractInventoryScreenMixin.java', 'mods/Visuals.java', 'mixin/GameRendererAccessor.java', 'mixin/FramebufferMixin.java', 'mixin/OverlayTextureAccessor.java'], hide: ['auto-gg', 'sound-mixer'], patch: ['old-id', 'old-normal', 'old-math', 'btn', 'rebuild', 'old-native', 'old-packages', 'old-tick', 'old-items', 'dc-shim', 'old-rotation'] },
  '1.19.3': { mcs: ['1.19.3', '1.19.4'], target: '1.19.4', loom: '1.14-SNAPSHOT', range: '>=1.19.3 <=1.19.4', java: 17, overlay: ['old-cape', '1.19.3', 'v-1.19.3'], exclude: ['mixin/TabMixin.java', 'mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/ShulkerTip.java', 'mixin/ItemStackMixin.java', 'mixin/ScoreboardNumbersMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java', 'mixin/InGameHudMixin.java', 'mixin/BossBarHudMixin.java', 'mixin/AbstractInventoryScreenMixin.java'], patch: ['old-id', 'old-normal', 'btn', 'rebuild', 'center-shadow', 'old-packages', 'old-tick', 'old-items', 'dc-shim'] },
  '1.20': { mcs: ['1.20', '1.20.1'], target: '1.20.1', loom: '1.14-SNAPSHOT', range: '>=1.20 <=1.20.1', java: 17, overlay: ['old-cape', '1.20'], exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/ShulkerTip.java', 'mixin/ItemStackMixin.java', 'mixin/ScoreboardNumbersMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java'], patch: ['old-id', 'old-normal', 'rebuild', 'old-preview-ui', 'old-packages', 'old-tick', 'old-items', 'cross-old'] },
  '1.20.2': { mcs: ['1.20.2', '1.20.3', '1.20.4'], target: '1.20.4', loom: '1.14-SNAPSHOT', range: '>=1.20.2 <=1.20.4', java: 17, exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/ShulkerTip.java', 'mixin/ItemStackMixin.java', 'mixin/ScoreboardNumbersMixin.java'], patch: ['old-id', 'old-normal', 'rebuild', 'old-packages', 'old-tick', 'old-items', 'cross-old'] },
  '1.20.5': { mcs: ['1.20.5', '1.20.6'], target: '1.20.6', loom: '1.14-SNAPSHOT', range: '>=1.20.5 <=1.20.6', exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java'], patch: ['old-vertex', 'old-packages', 'old-tick', 'cross-float'] },
  '1.21': { mcs: ['1.21', '1.21.1'], target: '1.21.1', loom: '1.14-SNAPSHOT', range: '>=1.21 <=1.21.1' },
  '1.21.2': { mcs: ['1.21.2', '1.21.3', '1.21.4'], target: '1.21.4', loom: '1.14-SNAPSHOT', range: '>=1.21.2 <=1.21.4', overlay: ['1.21.2', 'v-1.21.2'], exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java', 'mixin/BackgroundRendererMixin.java', 'mods/Visuals.java', 'mixin/FramebufferMixin.java', 'mixin/GameRendererAccessor.java', 'mixin/OverlayTextureAccessor.java', 'mixin/AbstractInventoryScreenMixin.java', 'mixin/EntityRenderDispatcherMixin.java', 'mixin/ItemEntityRendererMixin.java', 'mixin/ViewBobbingMixin.java', 'mixin/CapeStillMixin.java', 'mixin/SkyMixin.java'], patch: ['use-action'] },
  '1.21.5': { mcs: ['1.21.5'], target: '1.21.5', loom: '1.14-SNAPSHOT', range: '1.21.5', overlay: ['1.21.5', 'v-1.21.5'], exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java', 'mixin/BackgroundRendererMixin.java', 'mods/Visuals.java', 'mixin/FramebufferMixin.java', 'mixin/GameRendererAccessor.java', 'mixin/OverlayTextureAccessor.java', 'mixin/AbstractInventoryScreenMixin.java', 'mixin/EntityRenderDispatcherMixin.java', 'mixin/ItemEntityRendererMixin.java', 'mixin/ViewBobbingMixin.java', 'mixin/CapeStillMixin.java', 'mixin/SkyMixin.java'], patch: ['model-origin', 'use-action', 'tex-supplier', 'new-ui'] },
  '1.21.6': { mcs: ['1.21.6', '1.21.7', '1.21.8'], target: '1.21.8', loom: '1.14-SNAPSHOT', range: '>=1.21.6 <=1.21.8', overlay: ['1.21.5', 'v-1.21.6'], exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java', 'mixin/BackgroundRendererMixin.java', 'mods/Visuals.java', 'mixin/FramebufferMixin.java', 'mixin/GameRendererAccessor.java', 'mixin/OverlayTextureAccessor.java', 'mixin/AbstractInventoryScreenMixin.java', 'mixin/EntityRenderDispatcherMixin.java', 'mixin/ItemEntityRendererMixin.java', 'mixin/ViewBobbingMixin.java', 'mixin/CapeStillMixin.java', 'mixin/SkyMixin.java'], patch: ['model-origin', 'use-action', 'tex-supplier', 'new-ui'] },
  '1.21.9': { mcs: ['1.21.9', '1.21.10'], target: '1.21.10', loom: '1.14-SNAPSHOT', range: '>=1.21.9 <=1.21.10', overlay: ['1.21.9', 'v-1.21.9'], exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java', 'mixin/BackgroundRendererMixin.java', 'mods/Visuals.java', 'mixin/FramebufferMixin.java', 'mixin/GameRendererAccessor.java', 'mixin/OverlayTextureAccessor.java', 'mixin/AbstractInventoryScreenMixin.java', 'mixin/EntityRenderDispatcherMixin.java', 'mixin/ItemEntityRendererMixin.java', 'mixin/ViewBobbingMixin.java', 'mixin/CapeStillMixin.java', 'mixin/SkyMixin.java'], patch: ['model-origin', 'use-action', 'tex-supplier', 'new-ui', 'profile-name', 'keybind-category', 'badge-new', 'cmd-queue', 'key-input'] },
  '1.21.11': { mcs: ['1.21.11'], target: '1.21.11', loom: '1.14-SNAPSHOT', range: '1.21.11', overlay: ['1.21.9', 'v-1.21.11'], exclude: ['mods/WorldFx.java', 'mods/OutlineFx.java', 'mixin/WorldRendererMixin.java', 'mods/Skins3D.java', 'mods/Skins3DFeature.java', 'mixin/PlayerEntityRendererMixin.java', 'mixin/BackgroundRendererMixin.java', 'mods/Visuals.java', 'mixin/FramebufferMixin.java', 'mixin/GameRendererAccessor.java', 'mixin/OverlayTextureAccessor.java', 'mixin/AbstractInventoryScreenMixin.java', 'mixin/EntityRenderDispatcherMixin.java', 'mixin/ItemEntityRendererMixin.java', 'mixin/ViewBobbingMixin.java', 'mixin/CapeStillMixin.java', 'mixin/SkyMixin.java'], patch: ['equip-progress', 'model-origin', 'use-action', 'tex-supplier', 'new-ui', 'profile-name', 'keybind-category', 'render-layers', 'badge-new', 'cmd-queue', 'key-input'] }
};
const FILE_IDS = {
  'mods/Features.java': ['zoom', 'toggle-sprint', 'freelook', 'fullbright', 'time-changer', 'hitbox', 'combo-counter', 'reach-display', 'kill-effects', 'key-sounds', 'target-hud', 'kill-counter'],
  'mods/Extras.java': ['crosshair', 'attack-indicators', 'hurt-cam', 'inventory-hud', 'potion-effects', 'media-player', 'minimap', 'low-health-warning', 'snow-particles', 'optical-aim', 'shulker'],
  'mods/Tweaks.java': ['hit-sounds', 'crit-particles', 'auto-gg', 'toggle-sneak', 'sound-mixer', 'weather-changer', 'gui-scale', 'chat-tweaks', 'cinematic-camera', 'low-health-warning', 'snow-particles', 'screenshot-tool', 'custom-sky'],
  'mods/WorldFx.java': ['damage-indicator', 'tnt-timer', 'waypoints', 'arrow-trajectory', 'chunk-borders'],
  'mods/Minimap.java': ['minimap'],
  'mods/Media.java': ['media-player'],
  'mods/Jarvis.java': ['jarvis'],
  'mods/Visuals.java': ['rescale', 'hit-color', 'motion-blur'],
  'mods/OpticalAim.java': ['optical-aim'],
  'mods/OutlineFx.java': ['block-outline'],
  'mods/MouseTweaks.java': ['mouse-tweaks'],
  'mods/ShulkerTip.java': ['shulker'],
  'mods/Skins3D.java': ['3d-skins'],
  'mods/Skins3DFeature.java': ['3d-skins'],
  'mixin/GameRendererMixin.java': ['zoom', 'viewmodel', 'hurt-cam', 'totem', 'fov-changer'],
  'mixin/CameraFovMixin.java': ['zoom', 'viewmodel', 'fov-changer'],
  'mixin/ViewBobbingMixin.java': ['view-bobbing'],
  'mixin/HeldItemRendererMixin.java': ['viewmodel', 'animations', 'no-shading', 'shield-tweaks'],
  'mixin/PlayerEntityMixin.java': ['viewmodel'],
  'mixin/CapeStillMixin.java': ['animations'],
  'mixin/LivingEntityMixin.java': ['animations'],
  'mixin/BossBarHudMixin.java': ['boss-bar'],
  'mixin/InGameHudMixin.java': ['crosshair', 'attack-indicators', 'scoreboard'],
  'mixin/ScoreboardNumbersMixin.java': [],
  'mixin/EffectsHudMixin.java': ['hide-effects'],
  'mixin/BackgroundRendererMixin.java': ['fog-remover', 'clear-water'],
  'mixin/InGameOverlayRendererMixin.java': ['low-fire', 'clear-water'],
  'mixin/ParticleManagerMixin.java': ['particle-control'],
  'mixin/EntityRendererMixin.java': ['nametags'],
  'mixin/ChatHudMixin.java': ['chat-tweaks'],
  'mixin/TabMixin.java': ['tab'],
  'mixin/ClientWorldMixin.java': ['no-shading'],
  'mixin/SkyMixin.java': ['custom-sky'],
  'mixin/ItemEntityRendererMixin.java': ['item-physics'],
  'mixin/FramebufferMixin.java': ['rescale'],
  'mixin/WorldRendererMixin.java': ['block-outline'],
  'mixin/AbstractInventoryScreenMixin.java': ['potion-effects'],
  'mixin/ItemStackMixin.java': ['shulker'],
  'mixin/PlayerEntityRendererMixin.java': ['3d-skins'],
  'mixin/FovMultiplierMixin.java': ['fov-changer'],
  'mixin/OverlayTextureAccessor.java': ['hit-color'],
  'mixin/HandledScreenAccessor.java': ['mouse-tweaks'],
  'mixin/GameRendererAccessor.java': ['motion-blur'],
  'mixin/ClientPlayNetworkHandlerMixin.java': ['tps-display'],
  'mixin/KeyboardMixin.java': ['key-sounds', 'screenshot-tool'],
  'mixin/CameraMixin.java': ['freelook'],
  'mixin/EntityMixin.java': ['freelook'],
  'mixin/EntityRenderDispatcherMixin.java': ['hitbox'],
  'mixin/SimpleOptionAccessor.java': ['fullbright']
};
const UA = { 'User-Agent': 'SnowClient-build/1.0' };
const jget = async u => { const r = await fetch(u, { headers: UA }); if (!r.ok) throw new Error('HTTP ' + r.status + ' ' + u); return r.json(); };
const vnum = v => v.split('.').map(Number).reduce((a, n, i) => a + n * [1e6, 1e3, 1][i], 0);
function verPatch(f, s, target) {
  if (/ClothCape\.java$/.test(f)) {
    if (vnum(target) < vnum('1.21')) s = s.replace(/net\.minecraft\.entity\.player\.PlayerModelPart/g, 'net.minecraft.client.render.entity.PlayerModelPart');
    if (vnum(target) >= vnum('1.21.9')) s = s.replace(/\.isPartVisible\(/g, '.isModelPartVisible(');
  }
  // Búferes propios de los cosméticos (CosBatch): solo de 1.21 a 1.21.8; antes no existe BufferAllocator y desde 1.21.9 Minecraft ya los agrupa.
  if (vnum(target) < vnum('1.21') || vnum(target) >= vnum('1.21.9')) {
    if (/CosmeticsFeature\.java$/.test(f)) s = s.replace(/CosBatch\.buffer\(vertexConsumers, /g, 'vertexConsumers.getBuffer(');
    if (/WorldHook\.java$/.test(f)) s = s.replace(/.*CosBatch\.\w+\(\);\r?\n/g, '');
  }
  return s;
}
const walk = (d, fn) => { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const f = path.join(d, e.name); e.isDirectory() ? walk(f, fn) : fn(f); } };

async function resolve(mc) {
  const yarn = (await jget('https://meta.fabricmc.net/v2/versions/yarn/' + mc))[0];
  if (!yarn) throw new Error('No hay Yarn para ' + mc);
  const loaders = await jget('https://meta.fabricmc.net/v2/versions/loader');
  const loader = (loaders.find(x => x.stable) || loaders[0]).version;
  const api = await jget('https://api.modrinth.com/v2/project/fabric-api/version?game_versions=' + encodeURIComponent(JSON.stringify([mc])) + '&loaders=' + encodeURIComponent(JSON.stringify(['fabric'])));
  if (!api.length) throw new Error('No hay Fabric API para ' + mc);
  return { yarn: yarn.version, loader, api: api[0].version_number };
}

async function build(g, opts = {}) {
  const G = GROUPS[g]; if (!G) throw new Error('Grupo desconocido: ' + g + ' (usa ' + Object.keys(GROUPS).join(', ') + ' o all)');
  console.log('\n=== Grupo ' + g + ' (' + G.mcs.join(', ') + ') ===');
  const v = process.env.SNOW_PREPARE_ONLY ? { yarn: 'x', loader: 'x', api: 'x' } : await resolve(G.target);
  console.log('Minecraft ' + G.target + ' | Yarn ' + v.yarn + ' | Loader ' + v.loader + ' | Fabric API ' + v.api);
  const work = path.join(ADDON, 'build-variants', g);
  fs.rmSync(work, { recursive: true, force: true, maxRetries: 10, retryDelay: 500 });
  fs.mkdirSync(work, { recursive: true });
  fs.cpSync(path.join(ADDON, 'src'), path.join(work, 'src'), { recursive: true });
  for (const ov of [].concat(G.overlay || [])) fs.cpSync(path.join(ADDON, 'variants', ov, 'src'), path.join(work, 'src'), { recursive: true });
  // Antes de 1.21 no existe vertex(x, y, z, color, u, v, overlay, luz, nx, ny, nz) con color entero: Draw escribe los vértices por la cadena de siempre.
  const oldEmit = s => s.replace(/    \/\/ rápido\{[\s\S]*?\/\/ rápido\}/, `    private static void begin(MatrixStack.Entry e) {
    }

    private static void emit(VertexConsumer vc, MatrixStack.Entry e, float x, float y, float z, int c, float u, float v, int light) {
        vc.vertex(e.getPositionMatrix(), x, y, z).color(c >> 16 & 255, c >> 8 & 255, c & 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, 0f, 1f, 0f);
    }

    private static boolean back(float x, float y, float z, float nx, float ny, float nz) {
        return false;
    }

    private static boolean farView() {
        return false;
    }

    private static boolean bulkBegin(VertexConsumer vc, int max) {
        return false;
    }

    private static void put(float x, float y, float z, int c, float u, float v, int light) {
    }

    private static void bulkEnd() {
    }`);
  const P = G.patch || [];
  const patches = {
    'old-vertex': (f, s) => {
      s = s.replace(/Identifier\.of\(/g, 'new Identifier(');
      if (/Draw\.java$/.test(f)) s = oldEmit(s).replace(/\.normal\(e, 0f, 1f, 0f\);/g, '.normal(e, 0f, 1f, 0f).next();');
      return s;
    },
    'old-id': (f, s) => s.replace(/Identifier\.of\(/g, 'new Identifier('),
    'equip-progress': (f, s) => /HeldItemRendererMixin\.java$/.test(f) ? s.replace('ClientPlayerEntity;getAttackCooldownProgress(F)F', 'ClientPlayerEntity;getHandEquippingProgress(F)F').replace('p.getAttackCooldownProgress(tickDelta)', 'p.getHandEquippingProgress(tickDelta)') : s,
    'model-origin': (f, s) => /Emotes\.java$/.test(f) ? s.replace(/\.pivot([XYZ])\b/g, '.origin$1') : s,
    'old-normal': (f, s) => /Draw\.java$/.test(f) ? oldEmit(s).replace(/\.normal\(e, 0f, 1f, 0f\);/g, '.normal(e.getNormalMatrix(), 0f, 1f, 0f).next();')
      : /Skins3DFeature\.java$/.test(f) ? s.replace('.normal(e, v[k + 3], v[k + 4], v[k + 5]);', '.normal(e.getNormalMatrix(), v[k + 3], v[k + 4], v[k + 5]).next();') : s,
    'old-math': (f, s) => {
      if (/Draw\.java$/.test(f)) s = s.replace('import org.joml.Matrix4f;', 'import net.minecraft.util.math.Matrix4f;');
      if (/CosmeticsFeature\.java$/.test(f)) s = s.replace('import net.minecraft.util.math.RotationAxis;', 'import net.minecraft.util.math.Vec3f;').replace('RotationAxis.POSITIVE_Y.rotation(-0.9f)', 'Vec3f.POSITIVE_Y.getRadialQuaternion(-0.9f)');
      return s;
    },
    'old-native': (f, s) => /CapeManager\.java$/.test(f) ? s.replace('src.copyRect(img, 0, 0, 0, 0, 22, 17, false, false);', 'for (int yy = 0; yy < 17; yy++) for (int xx = 0; xx < 22; xx++) img.setColor(xx, yy, src.getColor(xx, yy));') : s,
    'center-shadow': (f, s) => /CosmeticsScreen\.java$/.test(f) ? s.replace(/\bdrawCenteredText\(/g, 'drawCenteredTextWithShadow(') : s,
    'btn': (f, s) => /Btn\.java$/.test(f) ? s : s.replace(/ButtonWidget\.builder\(/g, 'Btn.builder('),
    'rebuild': (f, s) => /CosmeticsScreen\.java$/.test(f) ? s.replace(/clearAndInit\(\);/g, 'this.clearChildren(); this.init();') : s,
    'old-preview': (f, s) => /CosmeticsScreen\.java$/.test(f) ? s.replace('InventoryScreen.drawEntity(ctx, x1, y1, x2, y2, Math.min(70, (y2 - y1) / 3), 0.0625f, mouseX, mouseY, client.player);', 'int px = (x1 + x2) / 2, py = y2 - 10;\n                InventoryScreen.drawEntity(ctx, px, py, Math.min(60, (y2 - y1) / 3), (float) (px - mouseX), (float) (py - 50 - mouseY), client.player);') : s,
    'old-preview-ui': (f, s) => /ui[\\/]Gfx\.java$/.test(f) ? s.replace('InventoryScreen.drawEntity(ctx, x1, y1, x2, y2, Math.min(70, (y2 - y1) / 3), 0.0625f, mx, my, client.player);', 'int cx = (x1 + x2) / 2, cy = y2 - 10;\n        InventoryScreen.drawEntity(ctx, cx, cy, Math.min(60, (y2 - y1) / 3), (float) (cx - mx), (float) (cy - 50 - my), client.player);') : s,
    'badge-new': (f, s) => /ui[\\/]Gfx\.java$/.test(f) ? s.replace(/Style\.EMPTY\.withFont\((\w+)\)/g, 'Style.EMPTY.withFont(new net.minecraft.text.StyleSpriteSource.Font($1))') : /Badge\.java$/.test(f) ? s.replace('Style.EMPTY.withFont(FONT)', 'Style.EMPTY.withFont(new net.minecraft.text.StyleSpriteSource.Font(FONT))').replace('entry.getProfile().getName()', 'entry.getProfile().name()') : s,
    'tex-supplier': (f, s) => /CapeManager\.java$/.test(f) ? s.replace(/new NativeImageBackedTexture\((\w+)\)/g, 'new NativeImageBackedTexture(() -> "snow_cosmetics", $1)') : s,
    'new-ui': (f, s) => /CosmeticsScreen\.java$/.test(f) ? s.replace(/, 0xFFFFFF\)/g, ', 0xFFFFFFFF)').replace(/, 0x9AA0A6\)/g, ', 0xFF9AA0A6)') : s,
    'profile-name': (f, s) => /Remote\.java$/.test(f) ? s.replace(/p\.getGameProfile\(\)\.getName\(\)/g, 'p.getGameProfile().name()') : s,
    'keybind-category': (f, s) => /SnowCosmetics\.java$/.test(f) ? s.replace('"key.categories.snow_cosmetics"', 'net.minecraft.client.option.KeyBinding.Category.create(net.minecraft.util.Identifier.of("snow_cosmetics", "main"))') : s,
    'old-packages': (f, s) => s.replace('import net.minecraft.block.enums.CameraSubmersionType;', 'import net.minecraft.client.render.CameraSubmersionType;').replace('import net.minecraft.item.tooltip.TooltipData;', 'import net.minecraft.client.item.TooltipData;').replace('import net.minecraft.entity.player.PlayerModelPart;', 'import net.minecraft.client.render.entity.PlayerModelPart;'),
    'old-items': (f, s) => s.replace(/ItemStack\.areItemsAndComponentsEqual\(/g, 'ItemStack.canCombine(').replace(/\.getEffectType\(\)\.value\(\)/g, '.getEffectType()'),
    'dc-shim': (f, s) => {
      s = s.replace(/import net\.minecraft\.client\.gui\.DrawContext;/g, 'import cc.snow.cosmetics.compat.DrawContext;').replace(/net\.minecraft\.client\.gui\.DrawContext/g, 'cc.snow.cosmetics.compat.DrawContext');
      if (/SnowCosmetics\.java$/.test(f)) s = s.replace('Hooks.drawHud(ctx);', 'Hooks.drawHud(new cc.snow.cosmetics.compat.DrawContext(ctx));');
      if (/Tweaks\.java$/.test(f)) s = s.replace('snow(ctx, sc.width, sc.height);', 'snow(new DrawContext(ctx), sc.width, sc.height);');
      return s;
    },
    'old-rotation': (f, s) => s.replace(/(?:net\.minecraft\.util\.math\.)?RotationAxis\.POSITIVE_([XYZ])\.rotationDegrees\(/g, 'net.minecraft.util.math.Vec3f.POSITIVE_$1.getDegreesQuaternion(').replace(/import net\.minecraft\.util\.math\.RotationAxis;\r?\n/, '').replace(/\be\.isInfinite\(\)/g, 'false').replace('s != null && s.players != null ? s.players.max() : -1', '-1')
      .replace(/org\.joml\.Matrix4f/g, 'net.minecraft.util.math.Matrix4f').replace(/net\.minecraft\.registry\.entry\.RegistryEntry/g, 'net.minecraft.util.registry.RegistryEntry')
      .replace(/net\.minecraft\.registry\.Registries\.(PARTICLE_TYPE|ENTITY_TYPE)/g, 'net.minecraft.util.registry.Registry.$1'),
    'old-tick': (f, s) => s.replace('MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true)', 'MinecraftClient.getInstance().getTickDelta()'),
    'cross-old': (f, s) => s.replace('snow$cross(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci)', 'snow$cross(DrawContext ctx, CallbackInfo ci)'),
    'cross-float': (f, s) => s.replace('snow$cross(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci)', 'snow$cross(DrawContext ctx, float tick, CallbackInfo ci)'),
    'cmd-queue': (f, s) => /HeldItemRendererMixin\.java$/.test(f) ? s.replace('VertexConsumerProvider vc, int light, CallbackInfo ci', 'net.minecraft.client.render.command.OrderedRenderCommandQueue vc, int light, CallbackInfo ci') : s,
    'key-input': (f, s) => /KeyboardMixin\.java$/.test(f) ? s.replace('private void snow$key(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {', 'private void snow$key(long window, int action, net.minecraft.client.input.KeyInput input, CallbackInfo ci) {\n        int key = input.key();') : s,
    'use-action': (f, s) => s.replace('import net.minecraft.util.UseAction;', 'import net.minecraft.item.consume.UseAction;'),
    'render-layers': (f, s) => /CosmeticsFeature\.java$/.test(f) ? s.replace('import net.minecraft.client.render.RenderLayer;', 'import net.minecraft.client.render.RenderLayers;').replace(/RenderLayer\.getEntityCutoutNoCull\(/g, 'RenderLayers.entityCutoutNoCull(') : s
  };
  walk(path.join(work, 'src'), f => {
    if (!f.endsWith('.java')) return;
    const o = fs.readFileSync(f, 'utf8'); let s = o;
    for (const k of P) s = patches[k](f, s);
    s = verPatch(f, s, G.target);
    if (LOD[g] === 'nofloat' && /EngineLabelMixin.java$/.test(f)) s = s.replace(', float tickDelta', '');
    // Crear el mundo del benchmark solo en 1.21.1 (la API cambia en cada versión); en las demás se copia ese mundo.
    if (vnum(G.target) >= vnum('1.21.6') && /Bench\.java$/.test(f)) s = s.replace(/c\.getFramebuffer\(\), (\w) ->/g, 'c.getFramebuffer(), 1, $1 ->');
    if (vnum(G.target) >= vnum('1.21.9') && /Bench\.java$/.test(f)) s = s.replace(/\.executeWithPrefix\(/g, '.parseAndExecute(');
    if (g !== '1.21' && /Bench\.java$/.test(f)) s = s.replace(/\/\/ crear\{[\s\S]*?\/\/ crear\}/, 'else SnowCosmetics.LOG.warn("[SnowBench] falta el mundo «{}»: cópialo de la instancia 1.21.1", WORLD);');
    if (s !== o) fs.writeFileSync(f, s);
  });
  if (P.includes('keybind-category')) {
    const ld = path.join(work, 'src', 'main', 'resources', 'assets', 'snow_cosmetics', 'lang');
    for (const f of fs.readdirSync(ld)) { const lf = path.join(ld, f), j = JSON.parse(fs.readFileSync(lf, 'utf8')); j['key.category.snow_cosmetics.main'] = 'Snow Cosmetics'; fs.writeFileSync(lf, JSON.stringify(j, null, 2)); }
  }
  const JAVA = path.join(work, 'src', 'main', 'java', 'cc', 'snow', 'cosmetics');
  const hidden = new Set(G.hide || []);
  const EXCL = process.env.SNOW_EXCLUDE_ALL ? Object.keys(FILE_IDS) : [].concat(G.exclude || []);
  if (!LOD[g]) EXCL.push('mixin/EngineSignTextMixin.java', 'mixin/EngineLabelMixin.java');
  if (vnum(G.target) < vnum('1.21') || vnum(G.target) >= vnum('1.21.9')) EXCL.push('CosBatch.java');
  if (!BENCH.includes(g)) EXCL.push('mods/Bench.java');
  if (!HUDC.includes(g)) EXCL.push('HudCache.java', 'mixin/HudCacheMixin.java', 'mixin/HudBlendMixin.java');
  for (const rel of EXCL) {
    fs.rmSync(path.join(JAVA, rel), { force: true });
    for (const id of FILE_IDS[rel] || []) hidden.add(id);
  }
  const mxf = path.join(work, 'src', 'main', 'resources', 'snow_cosmetics.mixins.json');
  const mx = JSON.parse(fs.readFileSync(mxf, 'utf8'));
  for (const k of ['client', 'mixins']) if (mx[k]) mx[k] = mx[k].filter(c => fs.existsSync(path.join(JAVA, 'mixin', c + '.java')));
  fs.writeFileSync(mxf, JSON.stringify(mx, null, 2));
  fs.writeFileSync(path.join(work, 'src', 'main', 'resources', 'assets', 'snow_cosmetics', 'unsupported.json'), JSON.stringify([...hidden].sort()));
  if (hidden.size) console.log('Ocultos en el menú (' + hidden.size + '): ' + [...hidden].sort().join(', '));
  const modJson = path.join(work, 'src', 'main', 'resources', 'fabric.mod.json');
  const mj = JSON.parse(fs.readFileSync(modJson, 'utf8')); mj.depends.minecraft = G.range;
  if (G.java && G.java < 21) { mj.depends.java = '>=' + G.java; mj.depends.fabricloader = '>=0.14.0'; }
  fs.writeFileSync(modJson, JSON.stringify(mj, null, 2));
  if (G.java && G.java < 21) {
    const mx = path.join(work, 'src', 'main', 'resources', 'snow_cosmetics.mixins.json');
    fs.writeFileSync(mx, fs.readFileSync(mx, 'utf8').replace('JAVA_21', 'JAVA_' + G.java));
  }
  fs.writeFileSync(path.join(work, 'gradle.properties'), 'org.gradle.jvmargs=-Xmx4g -XX:MaxMetaspaceSize=1g -Dfile.encoding=UTF-8\norg.gradle.daemon.performance.disable-logging=true\n');
  fs.writeFileSync(path.join(work, 'settings.gradle'), "pluginManagement { repositories { maven { url = 'https://maven.fabricmc.net/' }; gradlePluginPortal() } }\nrootProject.name = 'snow-cosmetics-" + g + "'\n");
  fs.writeFileSync(path.join(work, 'build.gradle'), `plugins { id 'fabric-loom' version '${G.loom}' }
version = '1.5.0'
group = 'cc.snow'
base { archivesName = 'snow-cosmetics-${g}' }
repositories { mavenCentral(); maven { url = 'https://maven.fabricmc.net/' } }
dependencies {
    minecraft 'com.mojang:minecraft:${G.target}'
    mappings 'net.fabricmc:yarn:${v.yarn}:v2'
    modImplementation 'net.fabricmc:fabric-loader:${v.loader}'
    modImplementation 'net.fabricmc.fabric-api:fabric-api:${v.api}'
}
tasks.withType(JavaCompile).configureEach { options.release = ${G.java || 21}; options.compilerArgs += ['-Xmaxerrs', '5000'] }\nprocessResources { inputs.property 'version', project.version; filesMatching('fabric.mod.json') { expand 'version': project.version } }
`);
  if (process.env.SNOW_PREPARE_ONLY || opts.prepareOnly) { console.log('Preparado sin compilar: ' + work); return work; }
  const r = cp.spawnSync((await require('./gradle').ensureGradle()) + ' build --no-daemon --console=plain', { cwd: work, stdio: 'inherit', shell: true });
  if (r.status !== 0) throw new Error('Gradle falló en el grupo ' + g + ' (copia el log completo para corregirlo)');
  const jar = fs.readdirSync(path.join(work, 'build', 'libs')).find(f => f.endsWith('.jar') && !/-(sources|dev)\.jar$/.test(f));
  if (!jar) throw new Error('No se generó el jar del grupo ' + g);
  fs.mkdirSync(OUT, { recursive: true });
  fs.copyFileSync(path.join(work, 'build', 'libs', jar), path.join(OUT, 'snow-cosmetics-' + g + '.jar'));
  console.log('OK -> assets/snowcosmetics/snow-cosmetics-' + g + '.jar');
}

const HUDC = ['1.21'];
// Grupos con el benchmark del juego (mods/Bench.java).
const BENCH = ['1.21', '1.21.2', '1.21.5', '1.21.6', '1.21.9', '1.21.11'];
const LOD = { '1.21': 1 };

const G26 = {
  '26.1': { mcs: ['26.1', '26.1.1', '26.1.2'], target: '26.1.2', api: '0.155.3+26.1.2', range: '>=26.1 <=26.1.2', overlay: ['26.1'], patch: ['m26', 'm26-mixins'], exclude: ['mods/Bench.java', 'mixin/EntityRendererMixin.java', 'mods/WorldHook.java'], hide: ['time-changer'] },
  '26.2': { mcs: ['26.2'], target: '26.2', api: '0.161.0+26.2', range: '>=26.2 <26.3', overlay: ['26.1', '26.2'], patch: ['m26', 'm26.2', 'm26-mixins', 'engine26.2'], exclude: ['mods/Bench.java', 'mixin/EntityRendererMixin.java', 'mods/WorldHook.java'], hide: ['time-changer'] },
  '26.3': { mcs: ['26.3'], target: '26.3', api: '0.166.2+26.3', range: '>=26.3 <26.4', overlay: ['26.1', '26.2', '26.3'], patch: ['m26', 'm26.2', 'm26.3', 'm26-mixins', 'engine26.2', 'engine26.3'], exclude: ['mods/Bench.java', 'mixin/EntityRendererMixin.java', 'mods/WorldHook.java', 'mixin/HeldItemRendererMixin.java'], hide: ['time-changer'] },
};
const P26 = {
  m26: (f, s) => s
    .replace(/DefaultVertexFormat\.NEW_ENTITY\b/g, 'DefaultVertexFormat.ENTITY')
    .replace(/\bGuiGraphics\b/g, 'GuiGraphicsExtractor')
    .replace(/net\.fabricmc\.fabric\.api\.client\.keybinding\.v1\.KeyBindingHelper/g, 'net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper')
    .replace(/\bKeyBindingHelper\.registerKeyBinding\(/g, 'KeyMappingHelper.registerKeyMapping(')
    .replace(/\bKeyBindingHelper\.getBoundKeyOf\(/g, 'KeyMappingHelper.getBoundKeyOf(')
    .replace(/\bClientCommandManager\b/g, 'ClientCommands')
    .replace(/\bTooltipComponentCallback\b/g, 'ClientTooltipComponentCallback')
    .replace(/ScreenEvents\.afterRender\(/g, 'ScreenEvents.afterExtract(')
    .replace(/\.displayClientMessage\(([^;]*), true\);/g, '.sendOverlayMessage($1);')
    .replace(/\.displayClientMessage\(([^;]*), false\);/g, '.sendSystemMessage($1);')
    .replace(/\bctx\.drawString\(/g, 'ctx.text(').replace(/\bctx\.drawCenteredString\(/g, 'ctx.centeredText(')
    .replace(/\bctx\.renderItem\(/g, 'ctx.item(').replace(/\bctx\.renderItemDecorations\(/g, 'ctx.itemDecorations(')
    .replace(/InventoryScreen\.renderEntityInInventoryFollowsMouse\(/g, 'InventoryScreen.extractEntityInInventoryFollowsMouse(')
    .replace(/public void render\(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta\)/g, 'public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta)')
    .replace(/super\.render\(ctx, mouseX, mouseY, delta\)/g, 'super.extractRenderState(ctx, mouseX, mouseY, delta)')
    .replace(/public void render\(PoseStack matrices, SubmitNodeCollector queue,/g, 'public void submit(PoseStack matrices, SubmitNodeCollector queue,')
    .replace(/RenderTypes\.entityCutoutNoCull\(/g, 'RenderTypes.entityCutout(')
    .replace(/\bLivingEntityFeatureRendererRegistrationCallback\b/g, 'LivingEntityRenderLayerRegistrationCallback')
    .replace('import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;', 'import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;')
    .replace('HudRenderCallback.EVENT.register((ctx, tick) -> {', 'HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("snow_cosmetics", "hud"), (ctx, tick) -> {')
    .replace(/Screens\.getButtons\(/g, 'Screens.getWidgets(')
    .replace(/\bClickType\b/g, 'ContainerInput')
    .replace(/\.handleInventoryMouseClick\(/g, '.handleContainerInput(')
    .replace(/\.resizeDisplay\(\)/g, '.resizeGui()')
    .replace(/\.getChat\(\)\.addMessage\(/g, '.getChat().addClientSystemMessage(')
    .replace(/\.getDayTime\(\)/g, '.getOverworldClockTime()')
    .replace(/\.getLevelData\(\)\.isRaining\(\)/g, '.isRaining()').replace(/\.getLevelData\(\)\.isThundering\(\)/g, '.isThundering()')
    .replace(/for \(ItemStack s : c\.nonEmptyItems\(\)\)/g, 'for (ItemStack s : (Iterable<ItemStack>) () -> java.util.stream.StreamSupport.stream(c.nonEmptyItems().spliterator(), false).map(net.minecraft.world.item.ItemStackTemplate::create).iterator())')
    .replace('w.setTimeFromServer(w.getGameTime(), t, false);', '// 26.x: la hora del mundo va por relojes (Time Changer se oculta)'),
  'm26.2': (f, s) => s.split('\n').map(l => /^\s*(import|package)\s/.test(l) ? l : l
    .replace(/((?:\bc|\bclient|\bmc|\bminecraft|Minecraft\.getInstance\(\)))\.options\.hideGui = true;/g, 'if (!$1.gui.hud.isHidden()) $1.gui.hud.toggle();')
    .replace(/((?:\bc|\bclient|\bmc|\bminecraft|Minecraft\.getInstance\(\)))\.options\.hideGui = false;/g, 'if ($1.gui.hud.isHidden()) $1.gui.hud.toggle();')
    .replace(/((?:\bc|\bclient|\bmc|\bminecraft|Minecraft\.getInstance\(\)))\.options\.hideGui\b/g, '$1.gui.hud.isHidden()')
    .replace(/((?:\bc|\bclient|\bmc|\bminecraft|Minecraft\.getInstance\(\)))\.screen\b(?!\(|\.v\d)/g, '$1.gui.screen()')
    .replace(/\bMinecraft\.renderNames\(\)/g, '!Minecraft.getInstance().gui.hud.isHidden()')
    .replace(/net\.minecraft\.client\.renderer\.MultiBufferSource\b/g, 'Object')
    .replace(/^(\s*)net\.minecraft\.client\.Minecraft\.getInstance\(\)\.font\.drawInBatch\(t, x, y, color, false, m\.last\(\)\.pose\(\), vc,.*$/, '$1// 26.2+: sin texto 3D')
    .replace(/((?:\bc|\bclient|\bmc|\bminecraft|Minecraft\.getInstance\(\)))\.setScreen\(/g, '$1.gui.setScreen(')
    .replace(/\.gui\.getChat\(\)/g, '.gui.hud.getChat()')
    .replace(/\bGui\.getMobEffectSprite\(/g, 'net.minecraft.client.gui.Hud.getMobEffectSprite(')
    .replace(/((?:\bc|\bclient|\bmc|\bminecraft|Minecraft\.getInstance\(\)))\.getMainRenderTarget\(\)/g, '$1.gameRenderer.mainRenderTarget()')
    .replace(/\.gameRenderer\.getMainCamera\(\)/g, '.gameRenderer.mainCamera()')
    .replace(/@Mixin\(Gui\.class\)/g, '@Mixin(net.minecraft.client.gui.Hud.class)')).join('\n'),
  'm26.3': (f, s) => {
    s = s.replace(/\borg\.lwjgl\.glfw\.GLFW\b/g, 'cc.snow.cosmetics.compat.GLFW')
      .replace(/InputConstants\.Type\.KEYSYM\b/g, 'InputConstants.Type.KEYBOARD')
      .replace(/\.mulPose\(Axis\./g, '.rotate(Axis.')
      .replace(/\.swinging\b/g, '.isSwinging()')
      .replace(/\bUtil\.getPlatform\(\)\.openUri\(/g, 'com.mojang.blaze3d.Blaze3D.openUri(');
    if (/MenuData\.java$/.test(f)) s = s.replace('k("Tecla", 342)', 'k("Tecla", 226)').replace('k("Tecla", 67)', 'k("Tecla", 6)');
    if (/SnowMenu\.java$/.test(f)) s = s.replace('code != 256)', 'code != 41)').replace('code == 259 &&', 'code == 42 &&');
    return s;
  },
  'engine26.2': (f, s) => /EngineBlockEntityMixin\.java$/.test(f) ? s.replace('ModelFeatureRenderer.CrumblingOverlay crumbling, CallbackInfoReturnable', 'ModelFeatureRenderer.CrumblingOverlay crumbling, boolean extra, CallbackInfoReturnable') : s,
  'engine26.3': (f, s) => /EngineEntityMixin\.java$/.test(f) ? s.replace('double x, double y, double z, CallbackInfoReturnable', 'double x, double y, double z, float partialTick, CallbackInfoReturnable') : s,
  'm26-mixins': (f, s) => {
    if (/CameraMixin\.java$/.test(f)) s = s.replace(/method = "setup"/g, 'method = "alignWithEntity"');
    if (/EngineTitleMixin\.java$/.test(f)) s = s.replace('method = "getWindowTitle"', 'method = "createTitle"');
    if (/SplashOverlayMixin\.java$/.test(f)) s = s.replace(/method = "render"/g, 'method = "extractRenderState"');
    if (/TabMixin\.java$/.test(f)) s = s.replace(/method = "render"/g, 'method = "extractRenderState"').replace(/Lnet\/minecraft\/client\/gui\/(DrawContext|GuiGraphics);fill\(IIIII\)V/g, 'Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V');
    if (/BossBarHudMixin\.java$/.test(f)) s = s.replace(/method = "render"/g, 'method = "extractRenderState"').replace(/method = "drawBar\(/g, 'method = "extractBar(')
      .replace('Lnet/minecraft/client/gui/GuiGraphicsExtractor;drawTextWithShadow(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I', 'Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V');
    if (/EffectsHudMixin\.java$/.test(f)) s = s.replace('method = "renderStatusEffectOverlay"', 'method = "extractEffects"');
    if (/InGameHudMixin\.java$/.test(f)) s = s.replace('method = "renderCrosshair"', 'method = "extractCrosshair"').replace('method = "method_55440"', 'method = "displayScoreboardSidebar"');
    if (/HeldItemRendererMixin\.java$/.test(f)) s = s.replace(/LocalPlayer;get(AttackCooldownProgress|HandEquippingProgress)\(F\)F/, 'LocalPlayer;getItemSwapScale(F)F').replace(/p\.(getAttackStrengthScale|getAttackCooldownProgress|getHandEquippingProgress)\(tickDelta\)/g, 'p.getItemSwapScale(tickDelta)');
    if (/InGameOverlayRendererMixin\.java$/.test(f)) s = s.replace('method = "renderFloatingItem"', 'method = "renderItemActivationAnimation"').replace('Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V', 'Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V');
    return s;
  }
};

function jdkHome(major) {
  if (process.env['SNOW_JDK' + major]) return process.env['SNOW_JDK' + major];
  const base = 'C:\\Program Files\\Eclipse Adoptium';
  const d = fs.existsSync(base) && fs.readdirSync(base).find(n => n.startsWith('jdk-' + major + '.'));
  if (!d) throw new Error('Falta el JDK ' + major + ' (instala Temurin ' + major + ' o define SNOW_JDK' + major + ')');
  return path.join(base, d);
}

function gradleRun(cmd, cwd, args, jdk) {
  const env = Object.assign({}, process.env);
  if (jdk) env.JAVA_HOME = jdk;
  const extra = jdk ? ' "-Dorg.gradle.java.home=' + jdk + '"' : '';
  return cp.spawnSync(cmd + ' ' + args + ' --no-daemon --console=plain' + extra, { cwd, stdio: 'inherit', shell: true, env });
}

async function build26(g) {
  const G = G26[g];
  console.log('\n=== Grupo ' + g + ' (' + G.mcs.join(', ') + ') ===');
  const base = await build('1.21.11', { prepareOnly: true });
  fs.rmSync(path.join(base, 'remappedSrc'), { recursive: true, force: true });
  const mig = gradleRun(await require('./gradle').ensureGradle(), base, 'migrateMappings --mappings net.minecraft:mappings:1.21.11', jdkHome(21));
  if (mig.status !== 0 || !fs.existsSync(path.join(base, 'remappedSrc', 'cc'))) throw new Error('No se pudo traducir la fuente a los nombres de Mojang (migrateMappings)');
  const work = path.join(ADDON, 'build-variants', g);
  fs.rmSync(work, { recursive: true, force: true, maxRetries: 10, retryDelay: 500 });
  fs.mkdirSync(path.join(work, 'src', 'main', 'java'), { recursive: true });
  fs.cpSync(path.join(base, 'remappedSrc', 'cc'), path.join(work, 'src', 'main', 'java', 'cc'), { recursive: true });
  fs.cpSync(path.join(base, 'src', 'main', 'resources'), path.join(work, 'src', 'main', 'resources'), { recursive: true });
  for (const ov of [].concat(G.overlay || [])) {
    const d = path.join(ADDON, 'variants-26', ov, 'src');
    if (fs.existsSync(d)) fs.cpSync(d, path.join(work, 'src'), { recursive: true });
  }
  const JAVA = path.join(work, 'src', 'main', 'java', 'cc', 'snow', 'cosmetics');
  const hidden = new Set(JSON.parse(fs.readFileSync(path.join(work, 'src', 'main', 'resources', 'assets', 'snow_cosmetics', 'unsupported.json'), 'utf8')));
  for (const id of G.hide || []) hidden.add(id);
  for (const rel of G.exclude || []) {
    fs.rmSync(path.join(JAVA, rel), { force: true });
    for (const id of FILE_IDS[rel] || []) hidden.add(id);
  }
  walk(path.join(work, 'src'), f => {
    if (!f.endsWith('.java')) return;
    const o = fs.readFileSync(f, 'utf8'); let s = o;
    for (const k of G.patch || []) s = P26[k](f, s);
    if (s !== o) fs.writeFileSync(f, s);
  });
  const mxf = path.join(work, 'src', 'main', 'resources', 'snow_cosmetics.mixins.json');
  const mx = JSON.parse(fs.readFileSync(mxf, 'utf8'));
  mx.compatibilityLevel = 'JAVA_25';
  for (const k of ['client', 'mixins']) if (mx[k]) mx[k] = mx[k].filter(c => fs.existsSync(path.join(JAVA, 'mixin', c + '.java')));
  for (const ov of [].concat(G.overlay || [])) {
    const md = path.join(ADDON, 'variants-26', ov, 'src', 'main', 'java', 'cc', 'snow', 'cosmetics', 'mixin');
    if (fs.existsSync(md)) for (const f of fs.readdirSync(md)) { const c = f.replace(/\.java$/, ''); if (f.endsWith('.java') && !mx.client.includes(c)) mx.client.push(c); }
  }
  fs.writeFileSync(mxf, JSON.stringify(mx, null, 2));
  fs.writeFileSync(path.join(work, 'src', 'main', 'resources', 'assets', 'snow_cosmetics', 'unsupported.json'), JSON.stringify([...hidden].sort()));
  console.log('Ocultos en el menú (' + hidden.size + '): ' + [...hidden].sort().join(', '));
  const modJson = path.join(work, 'src', 'main', 'resources', 'fabric.mod.json');
  const mj = JSON.parse(fs.readFileSync(modJson, 'utf8'));
  mj.depends = { fabricloader: '>=0.20.1', minecraft: G.range, java: '>=25', 'fabric-api': '*' };
  fs.writeFileSync(modJson, JSON.stringify(mj, null, 2));
  const loader = (await jget('https://meta.fabricmc.net/v2/versions/loader')).find(x => x.stable).version;
  const trust = process.platform === 'win32' ? ' -Djavax.net.ssl.trustStoreType=Windows-ROOT' : '';
  fs.writeFileSync(path.join(work, 'gradle.properties'), 'org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8' + trust + '\n');
  fs.writeFileSync(path.join(work, 'settings.gradle'), "pluginManagement { repositories { maven { url = 'https://maven.fabricmc.net/' }; mavenCentral(); gradlePluginPortal() } }\nrootProject.name = 'snow-cosmetics-" + g + "'\n");
  fs.writeFileSync(path.join(work, 'build.gradle'), `plugins { id 'net.fabricmc.fabric-loom' version '1.19-SNAPSHOT' }
version = '1.5.0'
group = 'cc.snow'
base { archivesName = 'snow-cosmetics-${g}' }
dependencies {
    minecraft 'com.mojang:minecraft:${G.target}'
    implementation 'net.fabricmc:fabric-loader:${loader}'
    implementation 'net.fabricmc.fabric-api:fabric-api:${G.api}'
}
tasks.withType(JavaCompile).configureEach { options.release = 25; options.compilerArgs += ['-Xmaxerrs', '5000'] }
processResources { inputs.property 'version', project.version; filesMatching('fabric.mod.json') { expand 'version': project.version } }
`);
  if (process.env.SNOW_PREPARE_ONLY) { console.log('Preparado sin compilar: ' + work); return; }
  const r = gradleRun(await require('./gradle').ensureGradle('9.8.2'), work, 'build', jdkHome(25));
  if (r.status !== 0) throw new Error('Gradle falló en el grupo ' + g);
  const jar = fs.readdirSync(path.join(work, 'build', 'libs')).find(f => f.endsWith('.jar') && !/-(sources|dev)\.jar$/.test(f));
  if (!jar) throw new Error('No se generó el jar del grupo ' + g);
  fs.mkdirSync(OUT, { recursive: true });
  fs.copyFileSync(path.join(work, 'build', 'libs', jar), path.join(OUT, 'snow-cosmetics-' + g + '.jar'));
  console.log('OK -> assets/snowcosmetics/snow-cosmetics-' + g + '.jar');
}

(async () => {
  const arg = process.argv[2] || 'all';
  const list = arg === 'all' ? Object.keys(GROUPS).concat(Object.keys(G26)) : [arg];
  const ok = [], bad = [];
  for (const g of list) { try { await (G26[g] ? build26(g) : build(g)); ok.push(g); } catch (e) { console.error('\nERROR en ' + g + ': ' + e.message); bad.push(g); } }
  console.log('\nListos: ' + (ok.join(', ') || 'ninguno') + (bad.length ? ' | Fallaron: ' + bad.join(', ') : ''));
  process.exit(bad.length ? 1 : 0);
})();
