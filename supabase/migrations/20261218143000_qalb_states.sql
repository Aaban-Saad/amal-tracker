-- Each person's qalb tree as their own phone last worked it out, so the
-- people in their groups can see the same tree on their member page.
-- Written only by its owner (upsert after each sync); read by co-members
-- through co_member_qalb(). Holds no amal names, only the tree's state.
create table public.qalb_states (
  user_id uuid primary key references auth.users (id) on delete cascade,
  health real not null check (health between 0 and 100),
  xp bigint not null check (xp >= 0),
  streak int not null default 0 check (streak >= 0),
  resting boolean not null default false,
  as_of date not null,
  updated_at bigint not null default public.now_ms()
);

create trigger touch before insert or update on public.qalb_states
  for each row execute function public.touch_updated_at();

alter table public.qalb_states enable row level security;
create policy own on public.qalb_states for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create or replace function public.co_member_qalb()
returns table (user_id uuid, health real, xp bigint, streak int, resting boolean, as_of date, updated_at bigint)
language sql stable security definer set search_path = '' as
$$ select q.user_id, q.health, q.xp, q.streak, q.resting, q.as_of, q.updated_at
   from public.qalb_states q where q.user_id = auth.uid() or public.is_co_member(q.user_id) $$;

revoke execute on function public.co_member_qalb() from public, anon;
grant execute on function public.co_member_qalb() to authenticated;
grant select, insert, update, delete on public.qalb_states to authenticated;
