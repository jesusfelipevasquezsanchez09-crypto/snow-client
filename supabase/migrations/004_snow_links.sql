alter table public.players add column if not exists links jsonb not null default '{}';

create or replace function public.snow_link_who(p_key text) returns text
language plpgsql security definer set search_path = '' as $$
begin return private.who(p_key); end $$;

create or replace function public.snow_link_set(p_id text, p_provider text, p_uid text, p_name text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare rw int := 0; c jsonb := (select data->'linkRewards' from public.config where id = 1); tag text := 'link:' || p_provider;
begin
  if p_provider not in ('discord', 'youtube', 'twitter', 'tiktok', 'twitch') then raise exception 'Plataforma no válida'; end if;
  if exists (select 1 from public.players where id <> p_id and links->p_provider->>'id' = p_uid) then
    raise exception 'Esa cuenta ya está vinculada a otro jugador';
  end if;
  update public.players set links = links || jsonb_build_object(p_provider,
    jsonb_build_object('id', p_uid, 'name', left(coalesce(p_name, ''), 60), 'at', (extract(epoch from now()) * 1000)::bigint))
  where id = p_id;
  if coalesce(c->>p_provider, '') ~ '^\d{1,7}$' and (c->>p_provider)::int > 0
     and not exists (select 1 from public.players where id = p_id and tag = any(grants)) then
    rw := (c->>p_provider)::int;
    update public.players set coins = coins + rw, grants = grants || tag where id = p_id;
  end if;
  return jsonb_build_object('reward', rw);
end $$;

create or replace function public.snow_links(p_key text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key);
begin
  return (select coalesce(jsonb_object_agg(k, jsonb_build_object('name', v->>'name', 'at', v->'at')), '{}'::jsonb)
          from public.players p, jsonb_each(p.links) e(k, v) where p.id = me);
end $$;

create or replace function public.snow_unlink(p_key text, p_provider text) returns boolean
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key);
begin
  update public.players set links = links - p_provider where id = me;
  return true;
end $$;

revoke execute on function public.snow_link_who(text), public.snow_link_set(text, text, text, text),
  public.snow_links(text), public.snow_unlink(text, text) from public, anon, authenticated;
grant execute on function public.snow_link_who(text), public.snow_link_set(text, text, text, text) to service_role;
grant execute on function public.snow_links(text), public.snow_unlink(text, text) to anon, authenticated;
