# Menú de título de Snow Client

## Qué hace
- **Fondo animado:** 6 gifs de pixel art (cerezo, casa al atardecer, montañas, luna, espada en el bosque, lago rosado). Cada vez que se
  inicia Minecraft se elige uno al azar. También hay "Estrellas", "Imagen propia (PNG)" y "Color liso".
- **Solo los botones, a un lado:** panel pegado a la izquierda con el logo y las filas Un jugador, Multijugador, Servidores Asociados,
  Cosméticos, Tienda, **Temas** y Salir. Sin personaje.
- **Temas** (botón nuevo): cada jugador cambia
  1. el FONDO (aleatorio al iniciar o uno fijo, con vista previa),
  2. la FUENTE de las letras (8 fuentes limpias libres (Outfit, Inter, Montserrat, Nunito, Space Grotesk, Exo 2, Rajdhani, Lilita One) + la de Minecraft),
  3. el COLOR de los botones (10 colores o uno personalizado con el selector de tono),
  y además cuánto se oscurece el fondo y la velocidad del gif. Se ve en vivo y se guarda en config/snow-menu-title.json.
- Imagen propia: un PNG en config/snow-menu/fondo.png y elegir "Imagen propia" en Temas.
- Multijugador usa la lista en tarjetas (SnowServerScreen, con el color elegido).

## Dónde está
- snow-menu-anim-addon: TitleStyle.java (dibuja fondo/panel/filas), TitleThemesScreen.java (Temas), TitleConfig.java, TitleGifs.java,
  recursos en assets/snow_menu_anim (gifs en textures/gui/title/gifs, fuentes .ttf en font/).
- snow-cosmetics-addon: SnowScreens.java (arma el panel izquierdo y el botón Temas; llama al mod por reflexión).
- snow-menu-anim-addon/opcional: lo que se quitó (personaje, aldea de bloques, tarjeta de música, panel Jugar). Está fuera de src.

## Agregar un gif nuevo
1. Convierte el gif a cuadros PNG (máx. ~40) en textures/gui/title/gifs/<id>/f00.png, f01.png...
2. Añade el id, nombre, cantidad de cuadros, ms por cuadro, ancho y alto en TitleGifs.java.

## Notas
- Fuentes: Outfit, Inter, Montserrat, Nunito, Space Grotesk, Exo 2, Rajdhani y Lilita One (licencia OFL, libres de uso).
- Sin compilar (compilar-cosmeticos.bat y snow-menu-anim-addon\compilar.bat). Si TitleThemesScreen o TitleStyle fallan al compilar,
  pega el error. Sin el mod snow_menu_anim el título queda como el original.

## Animaciones del menú (todas se pueden apagar en Temas)
- **Entrada:** el panel se desliza desde la izquierda, el logo cae y aparece, "SNOW CLIENT" se escribe letra por letra, los botones entran uno tras otro
  y el fondo sale desde negro. Se repite cada vez que vuelves al menú.
- **Botones:** al pasar el mouse el resaltado crece suave de izquierda a derecha, la línea de abajo se rellena de color, el texto se corre un poco
  y cambia de color con transición (no de golpe).
- **Logo:** vaivén suave y un halo del color de acento que late.
- **Fondo:** zoom muy lento, parallax (el fondo se mueve un poco según el mouse; intensidad regulable) y mezcla entre cuadros del gif para que se vea fluido.
- **Partículas:** ninguna, polvo (por defecto), nieve o luciérnagas.
- Archivos: TitleStyle.java (todas las animaciones) y las opciones en TitleConfig.java / TitleThemesScreen.java (sección ANIMACIONES).

## Animaciones v2 (mejoradas)
- Movimientos con rebote suave (el logo y los botones "pasan" un poquito y se asientan) en vez de frenar en seco.
- Brillo que cruza el logo cada pocos segundos (solo sobre los pixeles del logo).
- Parallax con inercia (el fondo sigue al mouse suavemente) y particulas con profundidad (las cercanas se mueven mas).
- La camara del fondo se acerca al abrir el menu.
- Botones: flechita que aparece a la derecha, efecto al pulsar (se hunde y destella).
- Nueva particula "Fugaces": polvo + una estrella fugaz cada ~5 segundos.
- En Temas: el panel entra deslizandose y la tarjeta de fondo elegida late.
