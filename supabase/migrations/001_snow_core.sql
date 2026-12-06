create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

create table public.players (
  id text primary key check (id ~ '^[0-9a-f]{32}$'),
  name text not null,
  name_lc text unique,
  coins integer not null default 0 check (coins >= 0),
  owned text[] not null default '{}',
  redeemed text[] not null default '{}',
  grants text[] not null default '{}',
  last_claim date,
  look jsonb,
  emote text,
  emote_at timestamptz,
  status text not null default 'launcher',
  detail text,
  seen_at timestamptz,
  created_at timestamptz not null default now()
);
create table public.sessions (
  key_hash text primary key,
  player text not null references public.players(id) on delete cascade,
  created_at timestamptz not null default now(),
  used_at timestamptz not null default now()
);
create index on public.sessions(player);
create table public.friends (
  a text not null references public.players(id) on delete cascade,
  b text not null references public.players(id) on delete cascade,
  requester text not null,
  accepted boolean not null default false,
  created_at timestamptz not null default now(),
  primary key (a, b),
  check (a < b)
);
create index on public.friends(b);
create table public.blocks (
  who text not null references public.players(id) on delete cascade,
  whom text not null references public.players(id) on delete cascade,
  primary key (who, whom)
);
create table public.messages (
  id bigint generated always as identity primary key,
  src text not null references public.players(id) on delete cascade,
  dst text not null references public.players(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 500),
  at timestamptz not null default now()
);
create index on public.messages(dst, id);
create index on public.messages(src, id);
create table public.config (
  id integer primary key default 1 check (id = 1),
  data jsonb not null default '{}',
  rev bigint not null default 0
);
insert into public.config(id, data, rev) values (1, '{}', 0);
create table private.admin (id integer primary key default 1 check (id = 1), pass_hash text not null);
insert into private.admin(pass_hash) values ('9f505a1e7bbd538c0a2d7bc3f19d56985a90d69c82e068d902a2a987024e42d5');

alter table public.players enable row level security;
alter table public.sessions enable row level security;
alter table public.friends enable row level security;
alter table public.blocks enable row level security;
alter table public.messages enable row level security;
alter table public.config enable row level security;
