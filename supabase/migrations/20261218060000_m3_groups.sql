-- M3: groups.
--
-- Membership and group settings now change only through the functions
-- below: the M2 update policies let a member set their own role to owner,
-- and an admin take the group's owner_id.

-- The app writes tier overrides as text, like amal tiers. No client used the column yet.
alter table public.groups alter column tier_overrides drop default;
alter table public.groups alter column tier_overrides type text using tier_overrides::text;
alter table public.groups alter column tier_overrides set default '{}';

-- Which group put an amal on a person's list, so leaving takes it off again.
alter table public.user_amals add column via_group uuid;

drop policy leave_or_remove on public.group_members;
drop policy admin_update on public.groups;
drop policy create_own on public.groups;

-- Upsert checks new rows against the SELECT policy, and can_read_template()
-- can't see a row being inserted, so group templates need an inline check too.
drop policy read on public.amal_templates;
create policy read on public.amal_templates for select to authenticated
  using (owner_user_id = (select auth.uid())
         or (owner_group_id is not null and public.is_member(owner_group_id))
         or public.can_read_template(id));

create or replace function public.create_group(group_name text) returns uuid
language plpgsql security definer set search_path = '' as
$$ declare gid uuid;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  insert into public.groups (name, owner_id) values (trim(group_name), auth.uid()) returning id into gid;
  return gid;
end $$;

create or replace function public.update_group(gid uuid, group_name text, week_start text, tiers text) returns void
language plpgsql security definer set search_path = '' as
$$ begin
  if not public.is_group_admin(gid) then raise exception 'only owners and admins can do this'; end if;
  if week_start not in ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY') then
    raise exception 'unknown week start';
  end if;
  update public.groups set name = trim(group_name), week_start = update_group.week_start, tier_overrides = tiers
    where id = gid;
end $$;

create or replace function public.delete_group(gid uuid) returns void
language plpgsql security definer set search_path = '' as
$$ begin
  if not exists (select 1 from public.groups where id = gid and owner_id = auth.uid()) then
    raise exception 'only the owner can delete the group';
  end if;
  update public.groups set deleted_at = public.now_ms() where id = gid;
end $$;

create or replace function public.leave_group(gid uuid) returns void
language plpgsql security definer set search_path = '' as
$$ begin
  if exists (select 1 from public.groups where id = gid and owner_id = auth.uid()) then
    raise exception 'hand the group to someone else or delete it first';
  end if;
  update public.group_members set left_at = public.now_ms()
    where group_id = gid and user_id = auth.uid() and left_at is null;
end $$;

-- Admins remove members; only the owner removes admins. Nobody removes the owner.
create or replace function public.remove_member(gid uuid, member uuid) returns void
language plpgsql security definer set search_path = '' as
$$ declare their_role text; is_owner boolean;
begin
  if not public.is_group_admin(gid) then raise exception 'only owners and admins can do this'; end if;
  select role into their_role from public.group_members where group_id = gid and user_id = member and left_at is null;
  if their_role is null then raise exception 'not a member'; end if;
  is_owner := exists (select 1 from public.groups where id = gid and owner_id = auth.uid());
  if their_role = 'owner' or (their_role = 'admin' and not is_owner) then
    raise exception 'only the owner can remove an admin';
  end if;
  update public.group_members set left_at = public.now_ms() where group_id = gid and user_id = member;
end $$;

create or replace function public.set_member_role(gid uuid, member uuid, new_role text) returns void
language plpgsql security definer set search_path = '' as
$$ begin
  if not exists (select 1 from public.groups where id = gid and owner_id = auth.uid()) then
    raise exception 'only the owner can change roles';
  end if;
  if new_role not in ('admin', 'member') then raise exception 'use transfer_group to change the owner'; end if;
  update public.group_members set role = new_role
    where group_id = gid and user_id = member and left_at is null and role <> 'owner';
end $$;

revoke execute on function public.create_group(text), public.update_group(uuid, text, text, text),
  public.delete_group(uuid), public.leave_group(uuid), public.remove_member(uuid, uuid),
  public.set_member_role(uuid, uuid, text) from public, anon;
grant execute on function public.create_group(text), public.update_group(uuid, text, text, text),
  public.delete_group(uuid), public.leave_group(uuid), public.remove_member(uuid, uuid),
  public.set_member_role(uuid, uuid, text) to authenticated;

-- The group feed refreshes live while it is open. Realtime applies the logs read policy.
alter publication supabase_realtime add table public.logs;
