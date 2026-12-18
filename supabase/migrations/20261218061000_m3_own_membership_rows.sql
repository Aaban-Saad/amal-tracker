-- A person who left or was removed must still see their own membership row
-- (and the group's name), so their other phones learn of it and drop the group.
create policy read_own on public.group_members for select to authenticated
  using (user_id = (select auth.uid()));
create policy read_former on public.groups for select to authenticated
  using (exists (select 1 from public.group_members m where m.group_id = id and m.user_id = (select auth.uid())));
