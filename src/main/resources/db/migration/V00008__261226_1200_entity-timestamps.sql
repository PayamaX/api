-- The defaults fill existing rows and rows inserted by SQL without these columns.
alter table "public"."client"
	add column "created" timestamp not null default (now() at time zone 'utc'),
	add column "updated" timestamp not null default (now() at time zone 'utc'),
	add column "deleted" timestamp;

alter table "public"."client_version"
	add column "created" timestamp not null default (now() at time zone 'utc'),
	add column "updated" timestamp not null default (now() at time zone 'utc'),
	add column "deleted" timestamp;

alter table "public"."client_version_endpoints"
	add column "created" timestamp not null default (now() at time zone 'utc'),
	add column "updated" timestamp not null default (now() at time zone 'utc'),
	add column "deleted" timestamp;

alter table "public"."payamak_report"
	add column "created" timestamp not null default (now() at time zone 'utc'),
	add column "updated" timestamp not null default (now() at time zone 'utc'),
	add column "deleted" timestamp;

alter table "public"."payamak_report_rule_process_result"
	add column "created" timestamp not null default (now() at time zone 'utc'),
	add column "updated" timestamp not null default (now() at time zone 'utc'),
	add column "deleted" timestamp;

-- ranked_origin already has updated and deleted. Its last update is the closest known creation time.
alter table "public"."ranked_origin"
	add column "created" timestamp not null default (now() at time zone 'utc');
update "public"."ranked_origin" set "created" = "updated";


alter table "public"."client" alter column "created" drop default;
alter table "public"."client" alter column "updated" drop default;
alter table "public"."client_version" alter column "created" drop default;
alter table "public"."client_version" alter column "updated" drop default;
alter table "public"."client_version_endpoints" alter column "created" drop default;
alter table "public"."client_version_endpoints" alter column "updated" drop default;
alter table "public"."payamak_report" alter column "created" drop default;
alter table "public"."payamak_report" alter column "updated" drop default;
alter table "public"."payamak_report_rule_process_result" alter column "created" drop default;
alter table "public"."payamak_report_rule_process_result" alter column "updated" drop default;
alter table "public"."ranked_origin" alter column "created" drop default;
