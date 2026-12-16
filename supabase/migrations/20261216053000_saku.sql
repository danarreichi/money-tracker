create table public.saku_entries (
 owner uuid not null references auth.users(id) on delete cascade,
 id text not null check(length(id) between 1 and 48),
 day date not null,
 salary bigint not null check(salary between 0 and 999999999999),
 amount bigint not null check(amount between 0 and 999999999999),
 fixed_cost bigint not null default 0 check(fixed_cost between 0 and amount),
 category text not null check(length(category)<=40),
 note text not null check(length(note)<=160),
 removed boolean not null default false,
 primary key(owner,id),
 constraint valid_entry check (
   (salary>0 and amount<=salary and extract(day from day)=1 and id='plan-'||to_char(day,'YYYY-MM') and not removed)
   or (salary=0 and amount>0 and fixed_cost=0 and id like 'tx-%')
 )
);
alter table public.saku_entries enable row level security;
revoke all on public.saku_entries from anon, public, authenticated;
grant select, insert, update on public.saku_entries to authenticated;
create policy own_entries on public.saku_entries for all to authenticated
 using (owner=(select auth.uid())) with check (owner=(select auth.uid()));

