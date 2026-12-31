-- Seeky 5.106 · Sincronização pela Internet entre um telemóvel e um computador já emparelhados.
-- O servidor guarda só blocos cifrados nos aparelhos (AES-256-GCM, chave derivada do emparelhamento que nunca sai deles).
-- Não há contas: cada par tem uma caixa com um nome e um segredo de 256 bits. As tabelas estão num esquema que a API não
-- expõe e sem nenhuma permissão para anon; só se entra pelas quatro funções abaixo, que pedem sempre o segredo da caixa.
begin;
create schema if not exists seeky_online;
revoke all on schema seeky_online from public;

create table if not exists seeky_online.boxes (
  id text primary key check (id ~ '^[a-f0-9]{64}$'),
  secret bytea not null check (octet_length(secret) = 32),
  closed boolean not null default false,
  bytes bigint not null default 0,
  created_at timestamptz not null default now(),
  used_at timestamptz not null default now()
);
create index if not exists boxes_used on seeky_online.boxes (used_at);
create sequence if not exists seeky_online.versions;
create table if not exists seeky_online.items (
  box text not null references seeky_online.boxes (id) on delete cascade,
  slot text not null check (slot ~ '^(phone|pc|m[a-f0-9]{40})$'),
  version bigint not null,
  data bytea not null check (octet_length(data) between 28 and 6291456),
  put_at timestamptz not null default now(),
  primary key (box, slot)
);
alter table seeky_online.items alter column data set storage external;
create table if not exists seeky_online.opened (
  who text not null, day date not null, n integer not null default 0, primary key (who, day)
);
alter table seeky_online.boxes enable row level security;
alter table seeky_online.items enable row level security;
alter table seeky_online.opened enable row level security;
revoke all on all tables in schema seeky_online from public;
revoke all on all sequences in schema seeky_online from public;

-- A caixa, trancada até ao fim do pedido, se o segredo estiver certo.
create or replace function seeky_online.enter(p_box text, p_secret text) returns seeky_online.boxes
language plpgsql security definer set search_path = '' as $$
declare b seeky_online.boxes;
begin
  if p_box !~ '^[a-f0-9]{64}$' or p_secret !~ '^[a-f0-9]{64}$' then raise sqlstate 'PT400' using message = 'pedido'; end if;
  select * into b from seeky_online.boxes where id = p_box for update;
  if b.id is null or b.secret <> pg_catalog.sha256(pg_catalog.decode(p_secret, 'hex')) then raise sqlstate 'PT404' using message = 'sem caixa'; end if;
  if b.closed then raise sqlstate 'PT410' using message = 'desligada'; end if;
  update seeky_online.boxes set used_at = pg_catalog.now() where id = p_box and used_at < pg_catalog.now() - interval '1 hour';
  return b;
end $$;

create or replace function seeky_online.box_open(p_box text, p_secret text) returns void
language plpgsql security definer set search_path = '' as $$
declare b seeky_online.boxes; h json; who text; times integer;
begin
  if p_box !~ '^[a-f0-9]{64}$' or p_secret !~ '^[a-f0-9]{64}$' then raise sqlstate 'PT400' using message = 'pedido'; end if;
  -- limpeza: caixas sem uso há 90 dias, contagens antigas
  delete from seeky_online.boxes where id in (select id from seeky_online.boxes where used_at < pg_catalog.now() - interval '90 days' limit 50);
  delete from seeky_online.opened where day < current_date - 2;
  select * into b from seeky_online.boxes where id = p_box for update;
  if b.id is not null then
    if b.secret <> pg_catalog.sha256(pg_catalog.decode(p_secret, 'hex')) then raise sqlstate 'PT404' using message = 'sem caixa'; end if;
    update seeky_online.boxes set closed = false, used_at = pg_catalog.now() where id = p_box;
    return;
  end if;
  h := nullif(pg_catalog.current_setting('request.headers', true), '')::json;
  -- guarda-se só o resumo do endereço, por dois dias, para travar a criação em massa
  who := pg_catalog.encode(pg_catalog.sha256(pg_catalog.convert_to(coalesce(h ->> 'cf-connecting-ip', h ->> 'x-forwarded-for', '') || current_date::text, 'UTF8')), 'hex');
  insert into seeky_online.opened as o (who, day, n) values (who, current_date, 1) on conflict on constraint opened_pkey do update set n = o.n + 1 returning n into times;
  if times > 100 then raise sqlstate 'PT429' using message = 'demasiadas caixas'; end if;
  if (select coalesce(sum(bytes), 0) from seeky_online.boxes) > 400000000 then raise sqlstate 'PT507' using message = 'sem espaço'; end if;
  insert into seeky_online.boxes (id, secret) values (p_box, pg_catalog.sha256(pg_catalog.decode(p_secret, 'hex'))) on conflict (id) do nothing;
end $$;

create or replace function seeky_online.box_put(p_box text, p_secret text, p_slot text, p_data text) returns bigint
language plpgsql security definer set search_path = '' as $$
declare b seeky_online.boxes; raw bytea; v bigint; total bigint;
begin
  if p_slot !~ '^(phone|pc|m[a-f0-9]{40})$' then raise sqlstate 'PT400' using message = 'pedido'; end if;
  if pg_catalog.length(p_data) > 8400000 then raise sqlstate 'PT413' using message = 'demasiado grande'; end if;
  b := seeky_online.enter(p_box, p_secret); raw := pg_catalog.decode(p_data, 'base64');
  if pg_catalog.octet_length(raw) not between 28 and 6291456 then raise sqlstate 'PT413' using message = 'demasiado grande'; end if;
  delete from seeky_online.items where box = p_box and slot like 'm%' and put_at < pg_catalog.now() - interval '45 days';
  select coalesce(sum(pg_catalog.octet_length(data)), 0) into total from seeky_online.items where box = p_box and slot <> p_slot;
  if total + pg_catalog.octet_length(raw) > 25000000 then raise sqlstate 'PT413' using message = 'caixa cheia'; end if;
  v := pg_catalog.nextval('seeky_online.versions');
  insert into seeky_online.items (box, slot, version, data) values (p_box, p_slot, v, raw)
    on conflict (box, slot) do update set version = excluded.version, data = excluded.data, put_at = pg_catalog.now();
  update seeky_online.boxes set bytes = total + pg_catalog.octet_length(raw), used_at = pg_catalog.now() where id = p_box;
  return v;
end $$;

-- {"version": n, "data": base64 ou nulo quando já é a conhecida}; version 0: ainda nada.
create or replace function seeky_online.box_get(p_box text, p_secret text, p_slot text, p_known bigint) returns json
language plpgsql security definer set search_path = '' as $$
declare b seeky_online.boxes; i record;
begin
  b := seeky_online.enter(p_box, p_secret);
  select version, case when version = p_known then null else pg_catalog.translate(pg_catalog.encode(data, 'base64'), E'\n', '') end as data into i from seeky_online.items where box = p_box and slot = p_slot;
  if not found then return pg_catalog.json_build_object('version', 0, 'data', null); end if;
  return pg_catalog.json_build_object('version', i.version, 'data', i.data);
end $$;

-- Desligar apaga tudo o que a caixa tinha; fica só a indicação, para o outro aparelho também parar.
create or replace function seeky_online.box_close(p_box text, p_secret text) returns void
language plpgsql security definer set search_path = '' as $$
begin
  perform seeky_online.enter(p_box, p_secret);
  delete from seeky_online.items where box = p_box;
  update seeky_online.boxes set closed = true, bytes = 0, used_at = pg_catalog.now() where id = p_box;
end $$;

-- O que a API vê: funções sem privilégios próprios que chamam as de cima.
create or replace function public.seeky_box_open(p_box text, p_secret text) returns void language sql security invoker set search_path = '' as $$ select seeky_online.box_open(p_box, p_secret) $$;
create or replace function public.seeky_box_put(p_box text, p_secret text, p_slot text, p_data text) returns bigint language sql security invoker set search_path = '' as $$ select seeky_online.box_put(p_box, p_secret, p_slot, p_data) $$;
create or replace function public.seeky_box_get(p_box text, p_secret text, p_slot text, p_known bigint) returns json language sql security invoker set search_path = '' as $$ select seeky_online.box_get(p_box, p_secret, p_slot, p_known) $$;
create or replace function public.seeky_box_close(p_box text, p_secret text) returns void language sql security invoker set search_path = '' as $$ select seeky_online.box_close(p_box, p_secret) $$;

revoke all on all functions in schema seeky_online from public;
revoke all on function public.seeky_box_open(text, text), public.seeky_box_put(text, text, text, text), public.seeky_box_get(text, text, text, bigint), public.seeky_box_close(text, text) from public;
grant usage on schema seeky_online to anon;
grant execute on function seeky_online.box_open(text, text), seeky_online.box_put(text, text, text, text), seeky_online.box_get(text, text, text, bigint), seeky_online.box_close(text, text) to anon;
grant execute on function public.seeky_box_open(text, text), public.seeky_box_put(text, text, text, text), public.seeky_box_get(text, text, text, bigint), public.seeky_box_close(text, text) to anon;
commit;
