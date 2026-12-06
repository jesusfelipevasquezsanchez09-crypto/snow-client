update public.config
set data = jsonb_set(data, '{update}', jsonb_build_object(
      'version', '1.0.4',
      'url', 'https://github.com/santiivlog/snow-client-release/releases/latest/download/SnowClient-Setup.exe',
      'notes', 'Nuevo: Letras de Canciones en 3D (donde miras, 8 fuentes y 7 animaciones), mascotas nuevas (Pingüino Emperador, Zorro Ártico y Búho Nival) y chat global en Social. Letras optimizadas.')),
    rev = (extract(epoch from now()) * 1000)::bigint;
