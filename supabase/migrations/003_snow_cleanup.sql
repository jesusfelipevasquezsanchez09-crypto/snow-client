create or replace function public.snow_cleanup() returns void
language plpgsql security definer set search_path = '' as $$
begin
  delete from public.messages where at < now() - interval '60 days';
  delete from public.sessions where used_at < now() - interval '90 days';
end $$;
revoke execute on function public.snow_cleanup() from public, anon, authenticated;
grant execute on function public.snow_cleanup() to service_role;

delete from public.players where id in ('aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb');
