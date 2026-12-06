const fs = require('fs');

function loadMods(srcHtml) {
  const s = fs.readFileSync(srcHtml, 'utf8');
  const a = s.indexOf('const modsData = [');
  const b = s.indexOf('];', a);
  const mods = eval(s.slice(a + 'const modsData = '.length, b + 1));
  const NEW = new Set(["lyrics", "own-nametag", "cape-physics", "scoreboard", "hide-effects", "tab", "chat-tweaks"]);
  const ON = new Set(['own-nametag', 'cape-physics', 'fps-display', 'cps-counter', 'keystrokes', 'toggle-sprint', 'zoom', 'ping', 'armor-status', 'fov-changer', 'saturation', 'direction-hud']);
  const clean = t => String(t).replace(/️/g, '');
  return mods.map(m => ({
    id: m.id, name: m.name, cat: m.cat, icon: m.icon, desc: clean(m.desc), isNew: NEW.has(m.id), on: ON.has(m.id),
    opts: m.opts.map(o => {
      if (o.type === 'text') {
        const alt = { 'toggle-sprint': ['[Sprinting (Toggled)]', '[Sprint]', 'Sprint ON'], 'combo-counter': ['Hits', 'Combo', 'x'] }[m.id] || [o.def];
        return { type: 'select', label: o.label, options: alt, def: o.def };
      }
      const r = { type: o.type, label: clean(o.label), def: o.def };
      if (o.type === 'range') { r.min = o.min; r.max = o.max; }
      if (o.type === 'select') r.options = o.options.map(clean), r.def = clean(o.def);
      return r;
    })
  }));
}

const EMOTES = [
  { id: 'wave', name: 'Saludo', cat: 'saludo', icon: 'fa-hand', desc: 'Saluda moviendo la mano.' },
  { id: 'salute', name: 'Saludo militar', cat: 'saludo', icon: 'fa-hand-peace', desc: 'Llévate la mano a la frente.' },
  { id: 'bow', name: 'Reverencia', cat: 'saludo', icon: 'fa-person-walking', desc: 'Una inclinación elegante.' },
  { id: 'clap', name: 'Aplaudir', cat: 'saludo', icon: 'fa-hands-clapping', desc: 'Aplausos para el rival.' },
  { id: 'dance', name: 'Baile Snow', cat: 'baile', icon: 'fa-music', desc: 'El baile oficial del cliente.', isNew: true },
  { id: 'floss', name: 'Floss', cat: 'baile', icon: 'fa-person-running', desc: 'Balancea los brazos al ritmo.' },
  { id: 'dab', name: 'Dab', cat: 'baile', icon: 'fa-face-smile', desc: 'Clásico entre los clásicos.' },
  { id: 'spin', name: 'Giro', cat: 'baile', icon: 'fa-star', desc: 'Gira sobre ti mismo.' },
  { id: 'flex', name: 'Fuerza', cat: 'accion', icon: 'fa-dumbbell', desc: 'Presume bíceps.' },
  { id: 'cheer', name: 'Celebrar', cat: 'accion', icon: 'fa-trophy', desc: 'Brazos arriba tras ganar.' },
  { id: 'sit', name: 'Sentarse', cat: 'accion', icon: 'fa-chair', desc: 'Siéntate en el suelo.' },
  { id: 'sleep', name: 'Dormir', cat: 'accion', icon: 'fa-bed', desc: 'Zzz... con partículas de sueño.' },
  { id: 'point', name: 'Señalar', cat: 'accion', icon: 'fa-hand-point-right', desc: 'Señala hacia donde miras.' },
  { id: 'facepalm', name: 'Facepalm', cat: 'accion', icon: 'fa-face-meh', desc: 'Cuando algo sale mal.' },
  { id: 'love', name: 'Corazón', cat: 'saludo', icon: 'fa-heart', desc: 'Lanza un corazón de nieve.', isNew: true },
  { id: 'rage', name: 'Furia', cat: 'accion', icon: 'fa-fire', desc: 'Puños al aire, humo azul.', isNew: true }
];

const COSMETICS = [
  { id: 'cape_snow_client', slot: 'cape', name: 'Snow Client', rar: 'legendary', desc: 'La S de cristal de hielo, animada (48 fotogramas).', anim: true },
  { id: 'wings_dragon_lunar', slot: 'wings', name: 'Alas de Dragón', rar: 'legendary', desc: 'Alas de dragón 3D con membranas que brillan en morado.', anim: true },
  { id: 'wings_angel', slot: 'wings', name: 'Alas de Ángel', rar: 'legendary', desc: 'Alas de ángel pixeladas estilo Lunar.', anim: true },
  { id: 'wings_negras', slot: 'wings', name: 'Alas Negras', rar: 'legendary', desc: 'Alas negras pequeñas con escamas, estilo Lunar.', anim: true },
  { id: 'wings_snow', slot: 'wings', name: 'Alas Snow', rar: 'legendary', desc: 'Alas de dragón lisas del set Snow.', anim: true },
  { id: 'hat_cinta_snow', slot: 'hat', name: 'Cinta Snow', rar: 'legendary', desc: 'Cinta con estrellas y el emblema de Snow en el nudo.', anim: true },
  { id: 'cape_emblema_snow', slot: 'cape', name: 'Capa Emblema Snow', rar: 'legendary', desc: 'El emblema de Snow con estrellas, del set Snow.' },
  { id: 'pet_dragon_azul', slot: 'pet', name: 'Dragón Azul', rar: 'legendary', desc: 'Mascota 3D con 6 poses. Vuela a tu lado y escupe fuego azul.', anim: true }
];
for (const t of [['galaxia', 'Galaxia'], ['nebulosa', 'Nebulosa'], ['nieve', 'Nieve'], ['negro', 'Negro'], ['cosmos', 'Cosmos'], ['fuego', 'Fuego'], ['aurora', 'Aurora'], ['oceano', 'Océano'], ['oro', 'Oro']]) COSMETICS.push(
  { id: 'cape_' + t[0], slot: 'cape', name: 'Capa ' + t[1], rar: 'legendary', desc: 'Set ' + t[1] + ' con el emblema de Snow.' },
  { id: 'wings_' + t[0], slot: 'wings', name: 'Alas ' + t[1], rar: 'legendary', desc: 'Alas de dragón del set ' + t[1] + '.', anim: true },
  { id: 'hat_cinta_' + t[0], slot: 'hat', name: 'Cinta ' + t[1], rar: 'legendary', desc: 'Cinta del set ' + t[1] + '.', anim: true });
const SLOTS = [
  { id: 'cape', name: 'Capas', icon: 'fa-flag' }, { id: 'wings', name: 'Alas', icon: 'fa-feather' },
  { id: 'hat', name: 'Sombreros', icon: 'fa-hat-wizard' }, { id: 'aura', name: 'Auras', icon: 'fa-sun' }, { id: 'pet', name: 'Mascotas', icon: 'fa-dragon' }
];
const PET_POSES = [['fly', 'Volando'], ['stand', 'De pie'], ['sit', 'Sentado'], ['sleep', 'Dormido'], ['fire', 'Lanzando fuego'], ['play', 'Jugando']];

const SETTINGS = [
  { group: 'General', items: [
    { id: 'tutorial', label: 'Mostrar consejos', desc: 'Pista corta en la parte baja del inicio.', type: 'toggle', def: true },
    { id: 'sounds', label: 'Sonidos del menú', desc: 'Clics con tono distinto al activar o desactivar.', type: 'toggle', def: true },
    { id: 'reduceAnim', label: 'Reducir animaciones', desc: 'Sin nieve ni parpadeos: ideal para PCs lentos.', type: 'toggle', def: false }
  ] },
  { group: 'Interfaz', items: [
    { id: 'accent', label: 'Color del menú', desc: 'Color de acento de todo el menú.', type: 'select', options: ['Cian', 'Violeta', 'Rosa', 'Verde', 'Naranja'], def: 'Cian' },
    { id: 'snow', label: 'Nieve animada', desc: 'Copos cayendo detrás del menú.', type: 'toggle', def: true },
    { id: 'bgop', label: 'Opacidad del fondo', desc: 'Qué tan oscuro es el fondo.', type: 'range', min: 30, max: 100, def: 80, unit: '%' }
  ] },
  { group: 'Cosméticos', items: [
    { id: 'showOwn', label: 'Mostrar mis cosméticos', desc: 'Dibuja tu capa, alas y mascota.', type: 'toggle', def: true },
    { id: 'showOthers', label: 'Ver cosméticos de otros', desc: 'Los de quienes usan Snow Client.', type: 'toggle', def: true },
    { id: 'badge', label: 'Logo Snow junto al nombre', desc: 'En el nametag y la lista de jugadores.', type: 'toggle', def: true }
  ] }
];

const PRESETS = {
  Default: null,
  PvP: ['cps-counter', 'keystrokes', 'ping', 'fps-display', 'armor-status', 'combo-counter', 'reach-display', 'toggle-sprint', 'fov-changer', 'pearl-cooldown', 'gapple-cooldown'],
  Survival: ['fps-display', 'saturation', 'armor-status', 'direction-hud', 'zoom', 'toggle-sprint', 'coordinates']
};

module.exports = { loadMods, EMOTES, COSMETICS, SLOTS, PET_POSES, SETTINGS, PRESETS };
