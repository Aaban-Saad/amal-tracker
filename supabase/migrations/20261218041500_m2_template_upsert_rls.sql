-- Upsert (INSERT ... ON CONFLICT) checks the new row against the SELECT policy, and
-- can_read_template() runs on a snapshot that can't see that row yet, so own
-- templates must be readable without the helper.
drop policy read on public.amal_templates;
create policy read on public.amal_templates for select to authenticated
  using (owner_user_id = (select auth.uid()) or public.can_read_template(id));
