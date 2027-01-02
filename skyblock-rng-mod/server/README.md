# The list of players with RNG Drop FX

Hypixel passes nothing on between mods, so players with the mod need one place where they find each other. This is it: one
Supabase Edge Function without packages, and one table. The mod works without it too; then friends find each other by code.

| File | What it is |
|------|------------|
| `supabase/functions/mod-users/index.ts` | The function: reads the list, puts a card on it, takes it off |
| `supabase/schema.sql` | The table and the three SQL functions that the Edge Function calls |
| `supabase/config.toml` | Switches off the login of Supabase for this function; it checks the key of the Minecraft account instead |
| `test/` | Tests: `node --test "server/test/*.test.ts"` (Node 22.18 or newer) |

## How a card gets on the list

1. The player says yes in the mod ("Share my text style"). Nothing is sent before.
2. The mod signs the card (account id, name, look of the name, time) with the key Mojang gives every account for signed chat.
3. The function checks that Mojang signed that key for this account, that the card was signed with it, that the card is
   less than an hour old, and at Mojang that the account has this name. Nobody can write a card for somebody else.
4. Of the look only colours and choices are kept. There is no place for a text.

Every mod downloads the whole list, at most every ten minutes and only if it has changed. So the function never learns who
meets whom. A card that did not come in again for 30 days is deleted; switching the setting off deletes it at once.

## Setting it up

1. Create a project of its own at supabase.com (region Frankfurt). Do not use the project of a website: this list is open to
   everyone who has the mod.
2. SQL Editor: run `supabase/schema.sql` once.
3. Deploy the function, from this folder:

   ```
   npx supabase login
   npx supabase functions deploy mod-users --project-ref <project ref>
   ```

   Or in the dashboard: Edge Functions, deploy a new function named `mod-users`, paste `index.ts`, and switch off
   "Verify JWT" in its settings.
4. Open `https://<project ref>.supabase.co/functions/v1/mod-users/cards`. It must show `{"cards":[]}`.
5. Put `https://<project ref>.supabase.co/functions/v1/mod-users` into `UserSync.ADDRESS` of the mod and build it. To try it
   first, write the address into `userServer` in `config/rngdropfx.json`.

Supabase pauses free projects that nobody used for a week; the players' games use this one all the time.
