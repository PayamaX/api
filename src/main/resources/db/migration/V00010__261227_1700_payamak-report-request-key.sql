-- Shared by the reports sent in one request. Unknown for reports stored before this column existed.
alter table "public"."payamak_report"
	add column "request_key" uuid;
