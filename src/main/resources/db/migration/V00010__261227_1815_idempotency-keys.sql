create table "public"."idempotency_key" (
	"id" bigint default nextval('id') not null,
	"global_id" uuid not null,
	"key" uuid not null,
	"created" timestamp not null,
	"updated" timestamp not null,
	"deleted" timestamp,
	primary key ("id"),
	constraint "uq__idempotency_key__global_id" unique ("global_id"),
	constraint "uq__idempotency_key__key" unique ("key")
);
