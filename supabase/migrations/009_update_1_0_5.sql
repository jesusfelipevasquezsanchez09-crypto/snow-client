update public.config
set data = jsonb_set(data, '{update}', jsonb_build_object(
      'version', '1.0.5',
      'url', 'https://github.com/santiivlog/snow-client-release/releases/latest/download/SnowClient-Setup.exe',
      'notes', 'Rendimiento: gráfica dedicada siempre, memoria de Java para cliente y cosméticos por distancia en lobbies llenos (ajustes nuevos en Configuración). El mod Snow ahora funciona de 1.19 a 26.3. Incluye las letras de canciones, mascotas nuevas y chat global.')),
    rev = (extract(epoch from now()) * 1000)::bigint;
