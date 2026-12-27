-- Unknown for reports stored before these columns existed.
-- "request_key" is shared by the reports sent in one request.
alter table "public"."payamak_report"
	add column "request_key" uuid,
	add column "request_ip" varchar(64),
	add column "request_client" varchar(128),
	add column "request_user_agent" varchar(512);
