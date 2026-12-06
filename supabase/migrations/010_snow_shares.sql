create table if not exists public.shares (
  code text primary key,
  owner text not null,
  data jsonb not null,
  uses int not null default 0,
  created_at timestamptz not null default now()
);
alter table public.shares enable row level security;
create index if not exists shares_owner_idx on public.shares (owner, created_at desc);

create or replace function public.snow_share_put(p_key text, p_data jsonb) returns text
language plpgsql security definer set search_path = '' as $$
declare
  me text := private.who(p_key);
  abc text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  v text;
  n int;
begin
  if p_data is null or jsonb_typeof(p_data) <> 'object' then raise exception 'Instancia vacía'; end if;
  if length(p_data::text) > 200000 then raise exception 'La instancia es demasiado grande para compartirla'; end if;
  select count(*) into n from public.shares where owner = me and created_at > now() - interval '1 hour';
  if n >= 20 then raise exception 'Has compartido muchas instancias seguidas, espera un poco'; end if;
  loop
    v := 'SNOW-';
    for i in 1..6 loop v := v || substr(abc, 1 + floor(random() * length(abc))::int, 1); end loop;
    exit when not exists (select 1 from public.shares where code = v);
  end loop;
  insert into public.shares (code, owner, data) values (v, me, p_data);
  return v;
end $$;

create or replace function public.snow_share_get(p_code text) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare d jsonb; c text := upper(trim(coalesce(p_code, '')));
begin
  if c !~ '^SNOW-[A-Z0-9]{6}$' then raise exception 'Código no válido'; end if;
  update public.shares set uses = uses + 1 where code = c returning data into d;
  if d is null then raise exception 'Ese código no existe'; end if;
  return d;
end $$;

revoke execute on function public.snow_share_put(text, jsonb), public.snow_share_get(text) from public;
grant execute on function public.snow_share_put(text, jsonb), public.snow_share_get(text) to anon, authenticated;
