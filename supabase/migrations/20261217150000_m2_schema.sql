-- M2: tables, row-level security and functions for sync and groups.
--
-- Column names are the app's Room fields in snake_case, so a Room row and a
-- server row are the same object. Moments are epoch milliseconds (bigint),
-- dates are `date`, rule JSON is stored as text exactly as the app wrote it.
-- Built-in amals live only in the app (fixed ids), so template_id columns
-- outside amal_versions have no foreign key.
-- Migrations only add or widen, so older APKs keep working.

create extension if not exists pg_cron;

-- Server clock in epoch ms. Every synced row gets it on every write, so a
-- wrong phone clock can't break the pull cursor.
create or replace function public.now_ms() returns bigint
language sql stable set search_path = '' as
$$ select (extract(epoch from clock_timestamp()) * 1000)::bigint $$;

create or replace function public.touch_updated_at() returns trigger
language plpgsql set search_path = '' as
$$ begin new.updated_at := public.now_ms(); return new; end $$;

-- ------------------------------------------------------------------ tables

create table public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  display_name text not null,
  salah_profile text not null,
  timezone text not null,
  hijri_offset int not null default 0,
  prayer_method text not null,
  asr_method text not null,
  latitude double precision,
  longitude double precision,
  location_name text,
  privacy text not null default 'details',
  start_date date not null,
  avatar_url text,
  created_at bigint not null,
  updated_at bigint not null default public.now_ms()
);

create table public.categories (
  key text primary key,
  name text not null,
  icon text not null,
  color bigint not null,
  sort_order int not null
);

insert into public.categories (key, name, icon, color, sort_order) values
  ('salah', 'Salah', '🕌', 4294296171, 0),
  ('tilawat', 'Tilawat', '📖', 4285504511, 1),
  ('azkar', 'Azkar', '📿', 4294948971, 2),
  ('sawm', 'Sawm', '🌙', 4290092031, 3),
  ('sadaqah', 'Sadaqah', '💝', 4294938545, 4),
  ('dua', 'Dua', '🤲', 4284405448, 5),
  ('ilm', 'Ilm', '🎓', 4287615999, 6),
  ('other', 'Other', '✨', 4290365142, 7);

create table public.groups (
  id uuid primary key default gen_random_uuid(),
  name text not null check (length(name) between 1 and 60),
  owner_id uuid not null references auth.users (id) on delete cascade,
  invite_code text not null unique default upper(substr(md5(gen_random_uuid()::text), 1, 8)),
  week_start text not null default 'SATURDAY',
  tier_overrides jsonb not null default '{}',
  created_at bigint not null default public.now_ms(),
  updated_at bigint not null default public.now_ms(),
  deleted_at bigint
);

create table public.group_members (
  group_id uuid not null references public.groups (id) on delete cascade,
  user_id uuid not null references auth.users (id) on delete cascade,
  role text not null default 'member' check (role in ('owner', 'admin', 'member')),
  joined_at bigint not null default public.now_ms(),
  left_at bigint,
  updated_at bigint not null default public.now_ms(),
  primary key (group_id, user_id)
);
create index group_members_user_idx on public.group_members (user_id);

create table public.amal_templates (
  id uuid primary key,
  owner_type text not null check (owner_type in ('user', 'group')),
  owner_user_id uuid references auth.users (id) on delete cascade,
  owner_group_id uuid references public.groups (id) on delete cascade,
  builtin_key text,
  name text not null,
  icon text not null,
  category_key text not null references public.categories (key),
  tracking_type text not null,
  unit text,
  prayer text,
  archived_at bigint,
  deleted_at bigint,
  created_at bigint not null,
  updated_at bigint not null default public.now_ms(),
  check ((owner_type = 'user' and owner_user_id is not null) or (owner_type = 'group' and owner_group_id is not null))
);
create index amal_templates_owner_user_idx on public.amal_templates (owner_user_id, updated_at);
create index amal_templates_owner_group_idx on public.amal_templates (owner_group_id);

create table public.amal_versions (
  template_id uuid not null references public.amal_templates (id) on delete cascade,
  effective_from date not null,
  target int not null,
  weight int not null,
  required boolean not null,
  recurrence text not null,
  tiers text not null default '{}',
  updated_at bigint not null default public.now_ms(),
  primary key (template_id, effective_from)
);

create table public.user_amals (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  template_id uuid not null,
  state text not null check (state in ('active', 'hidden', 'archived')),
  required_override boolean,
  replacement boolean not null default false,
  reminder text,
  sort_order int not null default 0,
  updated_at bigint not null default public.now_ms(),
  primary key (user_id, template_id)
);
create index user_amals_pull_idx on public.user_amals (user_id, updated_at);

-- Not in the original plan: when a person's own settings for an amal changed
-- (hidden, archived, restored, made optional), so past days keep their score.
create table public.user_amal_history (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  template_id uuid not null,
  effective_from date not null,
  active boolean not null,
  required_override boolean,
  updated_at bigint not null default public.now_ms(),
  primary key (user_id, template_id, effective_from)
);
create index user_amal_history_pull_idx on public.user_amal_history (user_id, updated_at);

create table public.group_amals (
  group_id uuid not null references public.groups (id) on delete cascade,
  template_id uuid not null,
  weight_override int,
  required boolean,
  added_at bigint not null default public.now_ms(),
  removed_at bigint,
  updated_at bigint not null default public.now_ms(),
  primary key (group_id, template_id)
);
create index group_amals_template_idx on public.group_amals (template_id);

create table public.logs (
  -- Derived on the phone from user, amal and period key.
  id uuid primary key,
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  template_id uuid not null,
  period_key text not null,
  value int not null default 0,
  tier text,
  prayed_at text,
  with_sunnah boolean not null default false,
  scale text,
  scale_reason text,
  late boolean not null default false,
  board_value int,
  board_tier text,
  logged_at bigint not null,
  updated_at bigint not null default public.now_ms(),
  deleted boolean not null default false,
  unique (user_id, template_id, period_key)
);
create index logs_pull_idx on public.logs (user_id, updated_at);
create index logs_template_idx on public.logs (template_id, user_id);

create table public.excuses (
  id uuid primary key,
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  start_date date not null,
  end_date date not null,
  reason text not null,
  scope text not null,
  updated_at bigint not null default public.now_ms(),
  deleted boolean not null default false,
  check (end_date >= start_date)
);
create index excuses_pull_idx on public.excuses (user_id, updated_at);

do $$
declare t text;
begin
  foreach t in array array['profiles', 'groups', 'group_members', 'amal_templates', 'amal_versions',
                           'user_amals', 'user_amal_history', 'group_amals', 'logs', 'excuses'] loop
    execute format('create trigger touch before insert or update on public.%I
                    for each row execute function public.touch_updated_at()', t);
  end loop;
end $$;

-- ------------------------------------------------------------------ helpers
-- Security definer, so policies can ask about membership without recursing
-- into group_members' own policies.

create or replace function public.is_member(gid uuid) returns boolean
language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.group_members m
                  where m.group_id = gid and m.user_id = auth.uid() and m.left_at is null) $$;

create or replace function public.is_group_admin(gid uuid) returns boolean
language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.group_members m
                  where m.group_id = gid and m.user_id = auth.uid() and m.left_at is null
                    and m.role in ('owner', 'admin')) $$;

-- True when the caller shares a current group with that user.
create or replace function public.is_co_member(other uuid) returns boolean
language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.group_members me
                  join public.group_members them on them.group_id = me.group_id
                  where me.user_id = auth.uid() and me.left_at is null
                    and them.user_id = other and them.left_at is null) $$;

-- A co-member's log is visible when its amal is in a shared group's set.
create or replace function public.can_read_log(owner uuid, tid uuid) returns boolean
language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.group_members me
                  join public.group_members them on them.group_id = me.group_id
                  join public.group_amals ga on ga.group_id = me.group_id
                  where me.user_id = auth.uid() and me.left_at is null
                    and them.user_id = owner and them.left_at is null
                    and ga.template_id = tid and ga.removed_at is null) $$;

create or replace function public.can_read_template(tid uuid) returns boolean
language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.amal_templates t where t.id = tid and (
                    t.owner_user_id = auth.uid()
                    or (t.owner_group_id is not null and public.is_member(t.owner_group_id))
                    or exists (select 1 from public.group_amals ga
                               where ga.template_id = t.id and public.is_member(ga.group_id)))) $$;

create or replace function public.can_write_template(tid uuid) returns boolean
language sql stable security definer set search_path = '' as
$$ select exists (select 1 from public.amal_templates t where t.id = tid and (
                    (t.owner_type = 'user' and t.owner_user_id = auth.uid())
                    or (t.owner_type = 'group' and public.is_group_admin(t.owner_group_id)))) $$;

-- ------------------------------------------------------------------ RLS

alter table public.profiles enable row level security;
alter table public.categories enable row level security;
alter table public.groups enable row level security;
alter table public.group_members enable row level security;
alter table public.amal_templates enable row level security;
alter table public.amal_versions enable row level security;
alter table public.user_amals enable row level security;
alter table public.user_amal_history enable row level security;
alter table public.group_amals enable row level security;
alter table public.logs enable row level security;
alter table public.excuses enable row level security;

-- Profiles hold the location, so only the owner reads the row; co-members
-- get the public columns through co_member_profiles().
create policy own on public.profiles for all to authenticated
  using (id = (select auth.uid())) with check (id = (select auth.uid()));

create policy read on public.categories for select to authenticated using (true);

create policy read on public.groups for select to authenticated
  using (public.is_member(id));
create policy create_own on public.groups for insert to authenticated
  with check (owner_id = (select auth.uid()));
create policy admin_update on public.groups for update to authenticated
  using (public.is_group_admin(id)) with check (public.is_group_admin(id));

create policy read on public.group_members for select to authenticated
  using (public.is_member(group_id));
-- Leaving is an update of one's own row; admins can set left_at on others.
create policy leave_or_remove on public.group_members for update to authenticated
  using (user_id = (select auth.uid()) or public.is_group_admin(group_id))
  with check (user_id = (select auth.uid()) or public.is_group_admin(group_id));

create policy read on public.amal_templates for select to authenticated
  using (public.can_read_template(id));
create policy insert_own on public.amal_templates for insert to authenticated
  with check ((owner_type = 'user' and owner_user_id = (select auth.uid()))
              or (owner_type = 'group' and public.is_group_admin(owner_group_id)));
create policy update_own on public.amal_templates for update to authenticated
  using (public.can_write_template(id))
  with check ((owner_type = 'user' and owner_user_id = (select auth.uid()))
              or (owner_type = 'group' and public.is_group_admin(owner_group_id)));

create policy read on public.amal_versions for select to authenticated
  using (public.can_read_template(template_id));
create policy write_insert on public.amal_versions for insert to authenticated
  with check (public.can_write_template(template_id));
create policy write_update on public.amal_versions for update to authenticated
  using (public.can_write_template(template_id)) with check (public.can_write_template(template_id));

create policy own on public.user_amals for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy own on public.user_amal_history for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create policy read on public.group_amals for select to authenticated
  using (public.is_member(group_id));
create policy admin_insert on public.group_amals for insert to authenticated
  with check (public.is_group_admin(group_id));
create policy admin_update on public.group_amals for update to authenticated
  using (public.is_group_admin(group_id)) with check (public.is_group_admin(group_id));

create policy read on public.logs for select to authenticated
  using (user_id = (select auth.uid()) or public.can_read_log(user_id, template_id));
create policy insert_own on public.logs for insert to authenticated
  with check (user_id = (select auth.uid()));
create policy update_own on public.logs for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

-- The reason is private: owner only. Co-members use group_excused_dates().
create policy own on public.excuses for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

-- Nothing here is for signed-out callers.
revoke all on all tables in schema public from anon;

-- ------------------------------------------------------------------ functions

-- The creator of a group becomes its owner member.
create or replace function public.add_group_owner() returns trigger
language plpgsql security definer set search_path = '' as
$$ begin
  insert into public.group_members (group_id, user_id, role) values (new.id, new.owner_id, 'owner');
  return new;
end $$;
create trigger add_owner after insert on public.groups
  for each row execute function public.add_group_owner();

create or replace function public.join_group(code text) returns uuid
language plpgsql security definer set search_path = '' as
$$ declare gid uuid;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  select id into gid from public.groups where invite_code = upper(trim(code)) and deleted_at is null;
  if gid is null then raise exception 'invite code not found'; end if;
  insert into public.group_members (group_id, user_id, role) values (gid, auth.uid(), 'member')
    on conflict (group_id, user_id) do update
      set left_at = null, joined_at = public.now_ms(), role = 'member'
      where public.group_members.left_at is not null;
  return gid;
end $$;

create or replace function public.regenerate_invite_code(gid uuid) returns text
language plpgsql security definer set search_path = '' as
$$ declare code text;
begin
  if not public.is_group_admin(gid) then raise exception 'only owners and admins can do this'; end if;
  code := upper(substr(md5(gen_random_uuid()::text), 1, 8));
  update public.groups set invite_code = code where id = gid;
  return code;
end $$;

create or replace function public.transfer_group(gid uuid, new_owner uuid) returns void
language plpgsql security definer set search_path = '' as
$$ begin
  if not exists (select 1 from public.groups where id = gid and owner_id = auth.uid()) then
    raise exception 'only the owner can transfer the group';
  end if;
  if not exists (select 1 from public.group_members where group_id = gid and user_id = new_owner and left_at is null) then
    raise exception 'the new owner must be a member';
  end if;
  update public.groups set owner_id = new_owner where id = gid;
  update public.group_members set role = 'admin' where group_id = gid and user_id = auth.uid();
  update public.group_members set role = 'owner' where group_id = gid and user_id = new_owner;
end $$;

-- Dates and scope of co-members' excuses in a group, never the reason.
create or replace function public.group_excused_dates(gid uuid)
returns table (user_id uuid, start_date date, end_date date, scope text, updated_at bigint, deleted boolean)
language sql stable security definer set search_path = '' as
$$ select e.user_id, e.start_date, e.end_date, e.scope, e.updated_at, e.deleted
   from public.excuses e
   join public.group_members m on m.user_id = e.user_id and m.group_id = gid and m.left_at is null
   where public.is_member(gid) $$;

-- Public columns of the people the caller shares a group with (no location).
create or replace function public.co_member_profiles()
returns table (id uuid, display_name text, avatar_url text, salah_profile text, timezone text,
               hijri_offset int, privacy text, start_date date, updated_at bigint)
language sql stable security definer set search_path = '' as
$$ select p.id, p.display_name, p.avatar_url, p.salah_profile, p.timezone,
          p.hijri_offset, p.privacy, p.start_date, p.updated_at
   from public.profiles p where p.id = auth.uid() or public.is_co_member(p.id) $$;

-- Removes every row of the caller (all user_id columns cascade) and the auth user.
-- Groups they own go with them, so hand those over first with transfer_group.
create or replace function public.delete_my_account() returns void
language plpgsql security definer set search_path = '' as
$$ begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  delete from auth.users where id = auth.uid();
end $$;

revoke execute on all functions in schema public from public, anon;
grant execute on function public.join_group(text), public.regenerate_invite_code(uuid),
  public.transfer_group(uuid, uuid), public.group_excused_dates(uuid),
  public.co_member_profiles(), public.delete_my_account(),
  public.is_member(uuid), public.is_group_admin(uuid), public.is_co_member(uuid),
  public.can_read_log(uuid, uuid), public.can_read_template(uuid), public.can_write_template(uuid),
  public.now_ms()
  to authenticated;

-- ------------------------------------------------------------------ purge
-- Soft deletes reach other phones through sync; after 30 days they go.

select cron.schedule('purge-soft-deletes', '17 3 * * *', $$
  delete from public.logs where deleted and updated_at < public.now_ms() - 30::bigint * 86400000;
  delete from public.excuses where deleted and updated_at < public.now_ms() - 30::bigint * 86400000;
  delete from public.amal_templates where deleted_at is not null and deleted_at < public.now_ms() - 30::bigint * 86400000;
  delete from public.groups where deleted_at is not null and deleted_at < public.now_ms() - 30::bigint * 86400000;
$$);

-- Trigger functions are not for calling over the API.
revoke execute on function public.add_group_owner(), public.touch_updated_at() from authenticated, anon, public;

-- The weekly GitHub Actions ping calls this, so the free project doesn't pause.
create or replace function public.keep_alive() returns int language sql stable set search_path = '' as $$ select 1 $$;
revoke execute on function public.keep_alive() from public;
grant execute on function public.keep_alive() to anon, authenticated;
