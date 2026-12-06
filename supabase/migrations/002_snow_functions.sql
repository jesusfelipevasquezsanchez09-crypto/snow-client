create or replace function private.who(p_key text) returns text
language plpgsql security definer set search_path = '' as $$
declare v text; h text;
begin
  if p_key is null or length(p_key) < 32 or length(p_key) > 128 then
    raise exception 'Sesión no válida, vuelve a iniciar sesión' using errcode = '28000';
  end if;
  h := encode(extensions.digest(p_key, 'sha256'), 'hex');
  update public.sessions set used_at = now() where key_hash = h and used_at < now() - interval '1 hour';
  select player into v from public.sessions where key_hash = h;
  if v is null then raise exception 'Sesión no válida, vuelve a iniciar sesión' using errcode = '28000'; end if;
  return v;
end $$;

create or replace function private.shop_cfg() returns jsonb
language sql stable security definer set search_path = '' as $$
  select coalesce(data->'shop', '{}'::jsonb) from public.config where id = 1
$$;

create or replace function private.price(p_id text) returns integer
language plpgsql stable security definer set search_path = '' as $$
declare p jsonb := private.shop_cfg()->'prices'->p_id;
begin
  if p is not null and (jsonb_typeof(p) = 'number' or (jsonb_typeof(p) = 'string' and (p #>> '{}') ~ '^\s*\d+(\.\d+)?\s*$')) then
    return greatest(0, floor((p #>> '{}')::numeric))::integer;
  end if;
  return case split_part(p_id, '_', 1) when 'cape' then 300 when 'wings' then 500 when 'hat' then 250 when 'aura' then 400 when 'pet' then 800 else 300 end;
end $$;

create or replace function private.me(p_id text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare r public.players; g jsonb; add int := 0; ids text[] := '{}';
begin
  select * into r from public.players where id = p_id for update;
  for g in select * from jsonb_array_elements(coalesce(private.shop_cfg()->'grants', '[]'::jsonb)) loop
    if jsonb_typeof(g) = 'object' and lower(coalesce(g->>'name', '')) = r.name_lc and coalesce(g->>'id', '') <> ''
       and not ((g->>'id') = any(r.grants)) and coalesce(g->>'coins', '') ~ '^\d{1,9}$' and (g->>'coins')::int > 0 then
      add := add + (g->>'coins')::int; ids := ids || (g->>'id');
    end if;
  end loop;
  if add > 0 then
    update public.players set coins = coins + add, grants = grants || ids where id = p_id returning * into r;
  end if;
  return jsonb_build_object('name', r.name, 'coins', r.coins, 'owned', to_jsonb(r.owned),
    'canClaim', r.last_claim is distinct from (now() at time zone 'utc')::date,
    'nextClaimAt', (extract(epoch from (date_trunc('day', now() at time zone 'utc') + interval '1 day')) * 1000)::bigint,
    'granted', add);
end $$;

create or replace function public.snow_shop() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare s jsonb := private.shop_cfg(); k text; v jsonb; pr jsonb := '{}'; d int := 10;
begin
  for k, v in select * from jsonb_each(case when jsonb_typeof(s->'prices') = 'object' then s->'prices' else '{}'::jsonb end) loop
    if jsonb_typeof(v) = 'number' or (jsonb_typeof(v) = 'string' and (v #>> '{}') ~ '^\s*\d+(\.\d+)?\s*$') then
      pr := pr || jsonb_build_object(k, greatest(0, floor((v #>> '{}')::numeric))::int);
    end if;
  end loop;
  if coalesce(s->>'daily', '') ~ '^\d{1,7}$' then d := (s->>'daily')::int; end if;
  return jsonb_build_object('prices', pr, 'catPrices', jsonb_build_object('cape', 300, 'wings', 500, 'hat', 250, 'aura', 400, 'pet', 800),
    'defaultPrice', 300, 'dailyCoins', d, 'packages', '[]'::jsonb, 'currency', 'USD');
end $$;

create or replace function public.snow_me(p_key text) returns jsonb
language plpgsql security definer set search_path = '' as $$
begin return private.me(private.who(p_key)); end $$;

create or replace function public.snow_claim(p_key text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key); d int := (public.snow_shop()->>'dailyCoins')::int; today date := (now() at time zone 'utc')::date;
begin
  if exists (select 1 from public.players where id = me and last_claim = today) then raise exception 'Ya reclamaste la recompensa de hoy'; end if;
  update public.players set coins = coins + d, last_claim = today where id = me;
  return private.me(me) || jsonb_build_object('gained', d);
end $$;

create or replace function public.snow_buy(p_key text, p_id text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key); r public.players; p int;
begin
  if p_id is null or p_id !~ '^(cape|wings|hat|aura|pet)_[a-z0-9_]{1,60}$' then raise exception 'Cosmético no válido'; end if;
  select * into r from public.players where id = me for update;
  if p_id = any(r.owned) then raise exception 'Ya tienes este cosmético'; end if;
  p := private.price(p_id);
  if r.coins < p then raise exception 'No tienes suficientes Snow Coins'; end if;
  update public.players set coins = coins - p, owned = owned || p_id where id = me;
  return private.me(me);
end $$;

create or replace function public.snow_redeem(p_key text, p_code text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key); c text := upper(trim(coalesce(p_code, ''))); g jsonb; n int;
begin
  select x into g from jsonb_array_elements(coalesce(private.shop_cfg()->'codes', '[]'::jsonb)) x
    where jsonb_typeof(x) = 'object' and upper(trim(coalesce(x->>'code', ''))) = c and c <> '' limit 1;
  if g is null or coalesce(g->>'coins', '') !~ '^\d{1,9}$' or (g->>'coins')::int <= 0 then raise exception 'Código no válido'; end if;
  if exists (select 1 from public.players where id = me and c = any(redeemed)) then raise exception 'Ya canjeaste este código'; end if;
  n := (g->>'coins')::int;
  update public.players set coins = coins + n, redeemed = redeemed || c where id = me;
  return private.me(me) || jsonb_build_object('gained', n);
end $$;

create or replace function public.snow_equip(p_key text, p_look jsonb) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key); r public.players; eq jsonb := '{}'; s text; v text; cape text; pose text; out jsonb;
begin
  select * into r from public.players where id = me;
  cape := p_look->>'customCape';
  if cape is not null and (length(cape) > 90000 or left(cape, 8) <> 'iVBORw0K' or cape !~ '^[A-Za-z0-9+/=]+$') then cape := null; end if;
  foreach s in array array['cape', 'wings', 'hat', 'aura', 'pet'] loop
    v := p_look->'equipped'->>s;
    if v is not null and s = 'cape' and v ~ '^custom_[A-Za-z0-9_.-]{1,60}$' and cape is not null then
      eq := eq || jsonb_build_object(s, v);
    elsif v is not null and v ~ ('^' || s || '_[a-z0-9_]{1,60}$') and (v = any(r.owned) or private.price(v) = 0) then
      eq := eq || jsonb_build_object(s, v);
    else
      eq := eq || jsonb_build_object(s, null);
    end if;
  end loop;
  pose := p_look->>'petPose';
  if pose is null or pose not in ('fly', 'stand', 'sit', 'sleep', 'fire', 'play') then pose := 'fly'; end if;
  out := jsonb_build_object('enabled', coalesce(p_look->'enabled', 'true'::jsonb) <> 'false'::jsonb, 'equipped', eq, 'petPose', pose,
    't', (extract(epoch from now()) * 1000)::bigint);
  if cape is not null and (eq->>'cape') like 'custom\_%' then out := out || jsonb_build_object('customCape', cape); end if;
  update public.players set look = out where id = me;
  return out - 'customCape';
end $$;

create or replace function public.snow_players(names text[]) returns jsonb
language sql stable security definer set search_path = '' as $$
  select coalesce(jsonb_object_agg(p.name_lc, p.look), '{}'::jsonb)
  from public.players p
  where p.look is not null and p.name_lc = any(
    select lower(n) from unnest(names[1:60]) n where n ~ '^\w{1,16}$')
$$;

create or replace function public.snow_emotes(names text[]) returns jsonb
language sql stable security definer set search_path = '' as $$
  select coalesce(jsonb_object_agg(p.name_lc, jsonb_build_object('id', p.emote, 'age', (extract(epoch from (now() - p.emote_at)) * 1000)::bigint)), '{}'::jsonb)
  from public.players p
  where p.emote is not null and p.emote_at > now() - interval '60 seconds' and p.name_lc = any(
    select lower(n) from unnest(names[1:60]) n where n ~ '^\w{1,16}$')
$$;

create or replace function public.snow_emote(p_key text, p_id text) returns boolean
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key);
begin
  if p_id is not null and p_id not in ('wave', 'salute', 'bow', 'clap', 'dance', 'floss', 'dab', 'spin', 'flex', 'cheer', 'sit', 'sleep', 'point', 'facepalm', 'love', 'rage') then
    raise exception 'Emote no válido';
  end if;
  update public.players set emote = p_id, emote_at = case when p_id is null then null else now() end where id = me;
  return true;
end $$;

create or replace function public.snow_social(p_key text, p_status text default null, p_detail text default null) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key); res jsonb;
begin
  update public.players set seen_at = now(),
    status = case when p_status in ('launcher', 'playing') then p_status else 'launcher' end,
    detail = left(nullif(trim(coalesce(p_detail, '')), ''), 60)
  where id = me;
  select jsonb_build_object(
    'me', (select name from public.players where id = me),
    'friends', coalesce((select jsonb_agg(jsonb_build_object('name', o.name, 'online', coalesce(o.seen_at > now() - interval '90 seconds', false),
         'status', o.status, 'detail', o.detail, 'seen', (extract(epoch from o.seen_at) * 1000)::bigint)
         order by coalesce(o.seen_at > now() - interval '90 seconds', false) desc, o.name_lc)
       from public.friends f join public.players o on o.id = case when f.a = me then f.b else f.a end
       where (f.a = me or f.b = me) and f.accepted), '[]'::jsonb),
    'incoming', coalesce((select jsonb_agg(o.name order by f.created_at desc) from public.friends f
       join public.players o on o.id = f.requester
       where (f.a = me or f.b = me) and not f.accepted and f.requester <> me), '[]'::jsonb),
    'outgoing', coalesce((select jsonb_agg(o.name order by f.created_at desc) from public.friends f
       join public.players o on o.id = case when f.a = me then f.b else f.a end
       where (f.a = me or f.b = me) and not f.accepted and f.requester = me), '[]'::jsonb),
    'blocked', coalesce((select jsonb_agg(o.name order by o.name_lc) from public.blocks b join public.players o on o.id = b.whom where b.who = me), '[]'::jsonb),
    'last', coalesce((select max(id) from public.messages where src = me or dst = me), 0)
  ) into res;
  return res;
end $$;

create or replace function public.snow_friend(p_key text, p_name text, p_action text) returns text
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key); t text; ta text; tb text; f public.friends;
begin
  select id into t from public.players where name_lc = lower(trim(coalesce(p_name, '')));
  if t is null then raise exception 'Ese jugador todavía no usa Snow Client'; end if;
  if t = me then raise exception 'No puedes agregarte a ti mismo'; end if;
  ta := least(me, t); tb := greatest(me, t);
  select * into f from public.friends where a = ta and b = tb;
  if p_action = 'add' then
    if exists (select 1 from public.blocks where who = me and whom = t) then raise exception 'Tienes bloqueado a ese jugador'; end if;
    if exists (select 1 from public.blocks where who = t and whom = me) then return 'Solicitud enviada'; end if;
    if f.a is not null and f.accepted then return 'Ya sois amigos'; end if;
    if f.a is not null and f.requester = t then
      update public.friends set accepted = true where a = ta and b = tb; return 'Ahora sois amigos';
    end if;
    if f.a is not null then return 'Ya le enviaste una solicitud'; end if;
    if (select count(*) from public.friends where (a = me or b = me) and requester = me and not accepted) >= 50 then
      raise exception 'Tienes demasiadas solicitudes pendientes';
    end if;
    insert into public.friends(a, b, requester) values (ta, tb, me);
    return 'Solicitud enviada';
  elsif p_action = 'accept' then
    if f.a is null or f.accepted or f.requester <> t then raise exception 'No hay solicitud de ese jugador'; end if;
    update public.friends set accepted = true where a = ta and b = tb; return 'Ahora sois amigos';
  elsif p_action in ('decline', 'remove', 'cancel') then
    delete from public.friends where a = ta and b = tb; return 'Listo';
  elsif p_action = 'block' then
    delete from public.friends where a = ta and b = tb;
    insert into public.blocks(who, whom) values (me, t) on conflict do nothing; return 'Jugador bloqueado';
  elsif p_action = 'unblock' then
    delete from public.blocks where who = me and whom = t; return 'Jugador desbloqueado';
  end if;
  raise exception 'Acción no válida';
end $$;

create or replace function public.snow_chat_send(p_key text, p_to text, p_body text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key); t text; v_body text := left(trim(coalesce(p_body, '')), 500); m public.messages;
begin
  if v_body = '' then raise exception 'Mensaje vacío'; end if;
  select id into t from public.players where name_lc = lower(trim(coalesce(p_to, '')));
  if t is null or not exists (select 1 from public.friends f where f.a = least(me, t) and f.b = greatest(me, t) and f.accepted) then
    raise exception 'Solo puedes escribir a tus amigos';
  end if;
  if exists (select 1 from public.blocks bl where (bl.who = t and bl.whom = me) or (bl.who = me and bl.whom = t)) then raise exception 'No puedes escribir a ese jugador'; end if;
  if (select count(*) from public.messages x where x.src = me and x.at > now() - interval '1 minute') >= 20 then
    raise exception 'Vas muy rápido, espera un momento';
  end if;
  insert into public.messages(src, dst, body) values (me, t, v_body) returning * into m;
  return jsonb_build_object('id', m.id, 'at', (extract(epoch from m.at) * 1000)::bigint);
end $$;

create or replace function public.snow_chat_poll(p_key text, p_after bigint default 0) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare me text := private.who(p_key);
begin
  return coalesce((select jsonb_agg(x order by (x->>'id')::bigint) from (
    select jsonb_build_object('id', m.id, 'from', s.name, 'to', d.name, 'me', m.src = me, 'body', m.body,
      'at', (extract(epoch from m.at) * 1000)::bigint) x
    from public.messages m join public.players s on s.id = m.src join public.players d on d.id = m.dst
    where (m.src = me or m.dst = me) and m.id > coalesce(p_after, 0)
      and not exists (select 1 from public.blocks bl where bl.who = me and bl.whom = m.src)
    order by m.id desc limit 300) q), '[]'::jsonb);
end $$;

create or replace function public.snow_config() returns jsonb
language sql stable security definer set search_path = '' as $$
  select data || jsonb_build_object('rev', rev) from public.config where id = 1
$$;

create or replace function public.snow_admin_publish(p_pass text, p_data jsonb) returns bigint
language plpgsql security definer set search_path = '' as $$
declare r bigint := (extract(epoch from now()) * 1000)::bigint;
begin
  if not exists (select 1 from private.admin where pass_hash = encode(extensions.digest('snow-admin-v1:' || coalesce(p_pass, ''), 'sha256'), 'hex')) then
    perform pg_sleep(1);
    raise exception 'Contraseña de administrador incorrecta';
  end if;
  if p_data is null or jsonb_typeof(p_data) <> 'object' or length(p_data::text) > 2000000 then raise exception 'Configuración no válida'; end if;
  update public.config set data = p_data - 'rev', rev = r where id = 1;
  return r;
end $$;

create or replace function public.snow_login(p_id text, p_name text) returns text
language plpgsql security definer set search_path = '' as $$
declare k text := encode(extensions.gen_random_bytes(32), 'hex'); lc text := lower(p_name);
begin
  if p_id !~ '^[0-9a-f]{32}$' or p_name !~ '^\w{1,16}$' then raise exception 'Perfil no válido'; end if;
  update public.players set name_lc = null where name_lc = lc and id <> p_id;
  insert into public.players(id, name, name_lc, seen_at) values (p_id, p_name, lc, now())
    on conflict (id) do update set name = excluded.name, name_lc = excluded.name_lc, seen_at = now();
  insert into public.sessions(key_hash, player) values (encode(extensions.digest(k, 'sha256'), 'hex'), p_id);
  delete from public.sessions where player = p_id and key_hash not in (
    select key_hash from public.sessions where player = p_id order by used_at desc limit 10);
  return k;
end $$;

revoke execute on all functions in schema public from public, anon, authenticated;
revoke execute on all functions in schema private from public, anon, authenticated;
grant usage on schema private to service_role;
grant execute on function public.snow_shop(), public.snow_me(text), public.snow_claim(text), public.snow_buy(text, text),
  public.snow_redeem(text, text), public.snow_equip(text, jsonb), public.snow_players(text[]), public.snow_emotes(text[]),
  public.snow_emote(text, text), public.snow_social(text, text, text), public.snow_friend(text, text, text),
  public.snow_chat_send(text, text, text), public.snow_chat_poll(text, bigint), public.snow_config(),
  public.snow_admin_publish(text, jsonb) to anon, authenticated;
grant execute on function public.snow_login(text, text) to service_role;
alter default privileges in schema public revoke execute on functions from public, anon, authenticated;
