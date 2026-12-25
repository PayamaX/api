create table "public"."client" (
	"id" bigint default nextval('id') not null,
	"global_id" uuid not null,
	"name" varchar(64) not null,
	primary key ("id")
);

create table "public"."client_version" (
	"id" bigint default nextval('id') not null,
	"global_id" uuid not null,
	"client_id" bigint not null,
	"version_code" varchar(64) not null,
	"version_number" integer not null,
	"version_key" varchar(128) not null,
	"download_link" varchar(512) not null,
	"released" timestamp not null,
	"deprecation" timestamp,
	"expiration" timestamp,
	"changes" varchar(4096) not null,
	primary key ("id")
);

create table "public"."client_version_endpoints" (
	"id" bigint default nextval('id') not null,
	"global_id" uuid not null,
	"client_version_id" bigint not null,
	"endpoints_version" integer not null,
	primary key ("id")
);

alter table
	"public"."client"
add
	constraint "uq__client__global_id" unique ("global_id");

alter table
	"public"."client"
add
	constraint "uq__client__name" unique ("name");

alter table
	"public"."client_version"
add
	constraint "uq__client_version__global_id" unique ("global_id");

alter table
	"public"."client_version"
add
	constraint "uq__client_version__version_key" unique ("version_key");

alter table
	"public"."client_version"
add
	constraint "uq__client_version__client_id__version_code" unique ("client_id", "version_code");

alter table
	"public"."client_version"
add
	constraint "uq__client_version__client_id__version_number" unique ("client_id", "version_number");

alter table
	"public"."client_version_endpoints"
add
	constraint "uq__client_version_endpoints__global_id" unique ("global_id");

alter table
	"public"."client_version_endpoints"
add
	constraint "uq__client_version_endpoints__version_id__endpoints" unique ("client_version_id", "endpoints_version");

alter table
	"public"."client_version"
add
	constraint "fk__client_version__client_id" foreign key ("client_id") references "public"."client" ("id");

alter table
	"public"."client_version_endpoints"
add
	constraint "fk__client_version_endpoints__client_version_id" foreign key ("client_version_id") references "public"."client_version" ("id");

-----------------------------
insert into
	"public"."client" ("id", "global_id", "name")
values
	(1, gen_random_uuid(), 'SWAGGER'),
	(2, gen_random_uuid(), 'AMN'),
	(3, gen_random_uuid(), 'AND');

insert into
	"public"."client_version" (
		"id",
		"global_id",
		"client_id",
		"version_code",
		"version_number",
		"version_key",
		"download_link",
		"released",
		"changes"
	)
select
	"id",
	gen_random_uuid(),
	"id",
	'_',
	1,
	"name" || '#1',
	'',
	now() at time zone 'utc',
	''
from
	"public"."client";

insert into
	"public"."client_version_endpoints" (
		"id",
		"global_id",
		"client_version_id",
		"endpoints_version"
	)
select
	"id",
	gen_random_uuid(),
	"id",
	1
from
	"public"."client_version";