-- RNG Drop FX: the list of players with this mod.
-- Run once in the SQL editor of a Supabase project of its own (never the one of a website or a shop).

create table public.cards (
  -- The account's id, 32 hexadecimal digits.
  id text primary key check (id ~ '^[0-9a-f]{32}$'),
  name text not null check (name ~ '^\w{1,16}$'),
  -- How the name looks: colours and choices, checked by the function before it is written. Null for no look.
  look jsonb check (pg_column_size(look) < 2048),
  -- When the player's game wrote the card, in milliseconds; an older card never replaces a newer one.
  t bigint not null,
  -- When the card last came in. After 30 days without one it is deleted.
  seen timestamptz not null default now()
);

create index cards_seen on public.cards (seen);

-- Nobody reads or writes the table directly: only the function does, with the key of the project.
alter table public.cards enable row level security;
revoke all on public.cards from anon, authenticated;
grant select, insert, update, delete on public.cards to service_role;

-- The whole list as one value, so the row limit of the API does not cut it off.
create function public.card_list() returns json
language sql stable set search_path = ''
as $$
  select coalesce(json_agg(json_strip_nulls(json_build_object('id', c.id, 'name', c.name, 't', c.t, 'look', c.look)) order by c.id), '[]'::json)
  from (
    select * from public.cards where seen > now() - interval '30 days' order by seen desc limit 20000
  ) c;
$$;

-- Puts a card on the list; false if a newer one of this account is there already. Forgets who was not seen for a month.
create function public.card_put(card_id text, card_name text, card_look jsonb, card_t bigint) returns boolean
language plpgsql set search_path = ''
as $$
begin
  delete from public.cards where seen < now() - interval '30 days' or (name = card_name and id <> card_id);
  insert into public.cards as c (id, name, look, t, seen) values (card_id, card_name, card_look, card_t, now())
  on conflict (id) do update set name = excluded.name, look = excluded.look, t = excluded.t, seen = now() where c.t <= excluded.t;
  return found;
end;
$$;

-- Takes an account off the list.
create function public.card_remove(card_id text, card_t bigint) returns void
language sql set search_path = ''
as $$
  delete from public.cards where id = card_id and t <= card_t;
$$;

revoke execute on function public.card_list(), public.card_put(text, text, jsonb, bigint), public.card_remove(text, bigint) from public, anon, authenticated;
grant execute on function public.card_list(), public.card_put(text, text, jsonb, bigint), public.card_remove(text, bigint) to service_role;
