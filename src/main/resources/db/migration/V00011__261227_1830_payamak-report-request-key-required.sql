-- Reports stored without a key each count as a request of their own.
update "public"."payamak_report" set "request_key" = gen_random_uuid() where "request_key" is null;

alter table "public"."payamak_report" alter column "request_key" set not null;
