create table if not exists public.news (
  id bigint generated always as identity primary key,
  kind text not null default 'news' check (kind in ('news', 'event')),
  title text not null check (char_length(title) between 1 and 80),
  body text not null default '' check (char_length(body) <= 2000),
  tag text not null default '' check (char_length(tag) <= 24),
  starts_at timestamptz, media_url text, media_type text check (media_type in ('image', 'video')), link text,
  author text not null, created_at timestamptz not null default now(), hidden boolean not null default false
);
