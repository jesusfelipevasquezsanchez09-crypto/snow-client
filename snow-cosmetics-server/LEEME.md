# Servidor de cosméticos de Snow Client

Hace que todos los jugadores con Snow Client vean los cosméticos de los demás (capa, alas, mascota).

## Cómo funciona
1. Cuando un jugador equipa algo (en el launcher o con el botón/tecla K dentro del juego), se envía a este servidor. Se identifica por su **nombre de Minecraft**, así funciona en servidores premium y no premium.
   - Cuenta premium: el servidor comprueba el token con Mojang; el nombre queda *verificado* y ya nadie más puede usarlo.
   - Sin cuenta premium: el primero que usa un nombre se lo queda (con una clave secreta que genera su launcher). Si luego llega el dueño premium de ese nombre, lo reclama.
2. El mod Snow Cosmetics, dentro del juego, pide cada ~30 s lo equipado de los jugadores que tiene cerca y los dibuja.

## Ponerlo en marcha
1. Necesitas un servidor/VPS (o un hosting de Node) con **Node 18+** y una dirección **HTTPS** pública (ej. `https://cosmeticos.tudominio.com`, detrás de nginx/Caddy/Cloudflare).
2. `node server.js` (puerto 8787; cambia con `PORT=...`; datos en `data.json`, o `DATA_FILE=...`). Sin dependencias: no hace falta `npm install`.
3. En el launcher, `app-config.json`: `"cosmeticsApi": "https://cosmeticos.tudominio.com"` (sin barra final) y vuelve a crear el instalador.
4. Recompila el mod (`snow-cosmetics-addon\compilar.bat`) y el instalador.

## Límites
- Funciona en servidores premium y no premium. En no premium nadie puede demostrar que un nombre es suyo: el primero se lo queda, salvo que el dueño premium lo reclame.
- Cada jugador necesita Snow Client con el mod (Fabric 1.21.1).
- El servidor no sabe qué compró cada uno (las compras son locales en el launcher), así que un jugador con conocimientos podría equiparse un cosmético sin comprarlo. Para impedirlo hace falta llevar las Snow Coins y compras también en un servidor.
