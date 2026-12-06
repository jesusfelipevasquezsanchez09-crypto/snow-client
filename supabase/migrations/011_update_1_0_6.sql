update public.config
set data = jsonb_set(data, '{update}', jsonb_build_object(
      'version', '1.0.6',
      'url', 'https://github.com/santiivlog/snow-client-release/releases/latest/download/SnowClient-Setup.exe',
      'notes', 'Mejoras y rendimiento.')),
    rev = (extract(epoch from now()) * 1000)::bigint;
